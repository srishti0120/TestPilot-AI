package com.testpilot.samples.grading;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Grading service managing students, courses, and grades.
 * Contains intentional bugs for testing.
 */
public class GradingService {

    private final Map<String, Student> students = new HashMap<>();
    private final Map<String, Course> courses = new HashMap<>();

    public Student createStudent(String id, String name, String email) {
        if (students.containsKey(id)) {
            throw new IllegalStateException("Student already exists: " + id);
        }
        Student student = new Student(id, name, email);
        students.put(id, student);
        return student;
    }

    public Course createCourse(String id, String name, String description, int credits) {
        if (courses.containsKey(id)) {
            throw new IllegalStateException("Course already exists: " + id);
        }
        Course course = new Course(id, name, description, credits);
        courses.put(id, course);
        return course;
    }

    public Student getStudent(String id) {
        return students.get(id);
    }

    public Course getCourse(String id) {
        return courses.get(id);
    }

    public void enrollStudent(String studentId, String courseId) {
        Student student = students.get(studentId);
        Course course = courses.get(courseId);
        if (student == null) {
            throw new IllegalArgumentException("Student not found: " + studentId);
        }
        if (course == null) {
            throw new IllegalArgumentException("Course not found: " + courseId);
        }
        student.enroll(course);
        course.enrollStudent(studentId);
    }

    public void addGrade(String studentId, String courseId, String assignmentName, double score, double maxScore) {
        Student student = students.get(studentId);
        Course course = courses.get(courseId);
        if (student == null) {
            throw new IllegalArgumentException("Student not found: " + studentId);
        }
        if (course == null) {
            throw new IllegalArgumentException("Course not found: " + courseId);
        }
        // BUG: Doesn't verify assignment exists in course
        Student.Grade grade = new Student.Grade(assignmentName, score, maxScore);
        student.addGrade(courseId, grade);
    }

    /**
     * Gets class ranking for a course.
     * BUG: Doesn't handle ties correctly.
     * BUG: Includes students with no grades.
     */
    public List<StudentRanking> getClassRanking(String courseId) {
        Course course = courses.get(courseId);
        if (course == null) {
            throw new IllegalArgumentException("Course not found: " + courseId);
        }

        List<StudentRanking> rankings = new ArrayList<>();
        for (String studentId : course.getEnrolledStudentIds()) {
            Student student = students.get(studentId);
            if (student != null) {
                double avg = student.getCourseAverage(courseId);
                rankings.add(new StudentRanking(student, avg));
            }
        }

        rankings.sort((a, b) -> Double.compare(b.average(), a.average()));

        // BUG: Ranking doesn't handle ties
        for (int i = 0; i < rankings.size(); i++) {
            rankings.get(i).setRank(i + 1);
        }

        return rankings;
    }

    /**
     * Calculates course statistics.
     * BUG: Division by zero if no students enrolled.
     */
    public CourseStatistics getCourseStatistics(String courseId) {
        Course course = courses.get(courseId);
        if (course == null) {
            throw new IllegalArgumentException("Course not found: " + courseId);
        }

        List<Double> allAverages = new ArrayList<>();
        for (String studentId : course.getEnrolledStudentIds()) {
            Student student = students.get(studentId);
            if (student != null) {
                double avg = student.getCourseAverage(courseId);
                if (avg > 0) {
                    allAverages.add(avg);
                }
            }
        }

        if (allAverages.isEmpty()) {
            return new CourseStatistics(0, 0, 0, 0, 0);
        }

        double sum = allAverages.stream().mapToDouble(Double::doubleValue).sum();
        double avg = sum / allAverages.size();
        double min = allAverages.stream().mapToDouble(Double::doubleValue).min().orElse(0);
        double max = allAverages.stream().mapToDouble(Double::doubleValue).max().orElse(0);

        // BUG: Standard deviation calculation is wrong (population vs sample)
        double variance = allAverages.stream()
                .mapToDouble(d -> Math.pow(d - avg, 2))
                .average()
                .orElse(0);
        double stdDev = Math.sqrt(variance);

        return new CourseStatistics(allAverages.size(), avg, min, max, stdDev);
    }

    public List<Student> getStudentsAtRisk(String courseId, double threshold) {
        Course course = courses.get(courseId);
        if (course == null) {
            throw new IllegalArgumentException("Course not found: " + courseId);
        }

        List<Student> atRisk = new ArrayList<>();
        for (String studentId : course.getEnrolledStudentIds()) {
            Student student = students.get(studentId);
            if (student != null) {
                double avg = student.getCourseAverage(courseId);
                if (avg > 0 && avg < threshold) {
                    atRisk.add(student);
                }
            }
        }
        return atRisk;
    }

    public Map<String, Double> getStudentGPAs() {
        Map<String, Double> gpas = new HashMap<>();
        for (Map.Entry<String, Student> entry : students.entrySet()) {
            gpas.put(entry.getKey(), entry.getValue().calculateGPA());
        }
        return gpas;
    }

    public static class StudentRanking {
        private final Student student;
        private final double average;
        private int rank;

        public StudentRanking(Student student, double average) {
            this.student = student;
            this.average = average;
        }

        public Student getStudent() { return student; }
        public double average() { return average; }
        public int getRank() { return rank; }
        public void setRank(int rank) { this.rank = rank; }
    }

    public static class CourseStatistics {
        private final int studentCount;
        private final double average;
        private final double min;
        private final double max;
        private final double stdDev;

        public CourseStatistics(int studentCount, double average, double min, double max, double stdDev) {
            this.studentCount = studentCount;
            this.average = average;
            this.min = min;
            this.max = max;
            this.stdDev = stdDev;
        }

        public int getStudentCount() { return studentCount; }
        public double getAverage() { return average; }
        public double getMin() { return min; }
        public double getMax() { return max; }
        public double getStdDev() { return stdDev; }
    }
}