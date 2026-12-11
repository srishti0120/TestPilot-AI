package com.testpilot.samples.grading;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Student with grades and GPA calculation.
 * Contains intentional bugs for testing.
 */
public class Student {

    private final String id;
    private final String name;
    private final String email;
    private final Map<String, List<Grade>> gradesByCourse;
    private final List<Enrollment> enrollments;

    public Student(String id, String name, String email) {
        this.id = Objects.requireNonNull(id, "Student ID cannot be null");
        this.name = Objects.requireNonNull(name, "Name cannot be null");
        this.email = Objects.requireNonNull(email, "Email cannot be null");
        this.gradesByCourse = new HashMap<>();
        this.enrollments = new ArrayList<>();
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }

    public void enroll(Course course) {
        if (course == null) {
            throw new IllegalArgumentException("Course cannot be null");
        }
        if (enrollments.stream().anyMatch(e -> e.getCourse().getId().equals(course.getId()))) {
            throw new IllegalStateException("Already enrolled in course: " + course.getId());
        }
        enrollments.add(new Enrollment(course));
    }

    public void addGrade(String courseId, Grade grade) {
        if (grade == null) {
            throw new IllegalArgumentException("Grade cannot be null");
        }
        if (!enrollments.stream().anyMatch(e -> e.getCourse().getId().equals(courseId))) {
            throw new IllegalStateException("Not enrolled in course: " + courseId);
        }
        gradesByCourse.computeIfAbsent(courseId, k -> new ArrayList<>()).add(grade);
    }

    public List<Grade> getGrades(String courseId) {
        return new ArrayList<>(gradesByCourse.getOrDefault(courseId, Collections.emptyList()));
    }

    public double getCourseAverage(String courseId) {
        List<Grade> grades = gradesByCourse.get(courseId);
        if (grades == null || grades.isEmpty()) {
            return 0.0; // BUG: Should throw or return Optional
        }
        return grades.stream()
                .mapToDouble(Grade::getScore)
                .average()
                .orElse(0.0);
    }

    /**
     * Calculates GPA across all courses.
     * BUG: Simple average of course averages - doesn't weight by credits.
     * BUG: Includes courses with no grades.
     */
    public double calculateGPA() {
        if (gradesByCourse.isEmpty()) {
            return 0.0;
        }
        double sum = 0;
        int count = 0;
        for (Map.Entry<String, List<Grade>> entry : gradesByCourse.entrySet()) {
            double avg = entry.getValue().stream()
                    .mapToDouble(Grade::getScore)
                    .average()
                    .orElse(0.0);
            sum += avg;
            count++;
        }
        // BUG: Doesn't weight by course credits
        return count > 0 ? sum / count : 0.0;
    }

    /**
     * Calculates weighted GPA.
     * BUG: Doesn't handle missing credits correctly.
     */
    public double calculateWeightedGPA(Map<String, Integer> courseCredits) {
        if (gradesByCourse.isEmpty()) {
            return 0.0;
        }
        double totalPoints = 0;
        int totalCredits = 0;
        for (Map.Entry<String, List<Grade>> entry : gradesByCourse.entrySet()) {
            String courseId = entry.getKey();
            Integer credits = courseCredits.get(courseId);
            if (credits == null || credits <= 0) {
                credits = 3; // BUG: Default assumption
            }
            double avg = entry.getValue().stream()
                    .mapToDouble(Grade::getScore)
                    .average()
                    .orElse(0.0);
            totalPoints += avg * credits;
            totalCredits += credits;
        }
        return totalCredits > 0 ? totalPoints / totalCredits : 0.0;
    }

    public List<String> getEnrolledCourseIds() {
        return enrollments.stream()
                .map(e -> e.getCourse().getId())
                .collect(Collectors.toList());
    }

    public boolean isEnrolled(String courseId) {
        return enrollments.stream().anyMatch(e -> e.getCourse().getId().equals(courseId));
    }

    public Map<String, Double> getAllCourseAverages() {
        Map<String, Double> result = new HashMap<>();
        for (String courseId : gradesByCourse.keySet()) {
            result.put(courseId, getCourseAverage(courseId));
        }
        return result;
    }

    public LetterGrade getLetterGrade(double score) {
        if (score >= 90) return LetterGrade.A;
        if (score >= 80) return LetterGrade.B;
        if (score >= 70) return LetterGrade.C;
        if (score >= 60) return LetterGrade.D;
        return LetterGrade.F;
    }

    public enum LetterGrade {
        A, B, C, D, F
    }

    public static class Grade {
        private final String assignmentName;
        private final double score;
        private final double maxScore;
        private final Date date;

        public Grade(String assignmentName, double score, double maxScore) {
            this.assignmentName = Objects.requireNonNull(assignmentName);
            if (score < 0 || score > maxScore) {
                throw new IllegalArgumentException("Invalid score: " + score + " out of " + maxScore);
            }
            if (maxScore <= 0) {
                throw new IllegalArgumentException("Max score must be positive");
            }
            this.score = score;
            this.maxScore = maxScore;
            this.date = new Date();
        }

        public String getAssignmentName() { return assignmentName; }
        public double getScore() { return score; }
        public double getMaxScore() { return maxScore; }
        public double getPercentage() { return (score / maxScore) * 100; }
        public Date getDate() { return date; }
    }

    public static class Enrollment {
        private final Course course;
        private final Date enrolledDate;

        public Enrollment(Course course) {
            this.course = Objects.requireNonNull(course);
            this.enrolledDate = new Date();
        }

        public Course getCourse() { return course; }
        public Date getEnrolledDate() { return enrolledDate; }
    }
}