package com.testpilot.samples.grading;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Course with assignments and students.
 */
public class Course {

    private final String id;
    private final String name;
    private final String description;
    private final int credits;
    private final List<Assignment> assignments;
    private final Set<String> enrolledStudentIds;

    public Course(String id, String name, String description, int credits) {
        this.id = Objects.requireNonNull(id, "Course ID cannot be null");
        this.name = Objects.requireNonNull(name, "Name cannot be null");
        this.description = description;
        if (credits <= 0) {
            throw new IllegalArgumentException("Credits must be positive");
        }
        this.credits = credits;
        this.assignments = new ArrayList<>();
        this.enrolledStudentIds = new HashSet<>();
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public int getCredits() { return credits; }
    public List<Assignment> getAssignments() { return new ArrayList<>(assignments); }
    public Set<String> getEnrolledStudentIds() { return new HashSet<>(enrolledStudentIds); }

    public void addAssignment(Assignment assignment) {
        if (assignment == null) {
            throw new IllegalArgumentException("Assignment cannot be null");
        }
        if (assignments.stream().anyMatch(a -> a.getId().equals(assignment.getId()))) {
            throw new IllegalStateException("Assignment already exists: " + assignment.getId());
        }
        assignments.add(assignment);
    }

    public void enrollStudent(String studentId) {
        enrolledStudentIds.add(studentId);
    }

    public void unenrollStudent(String studentId) {
        enrolledStudentIds.remove(studentId);
    }

    public boolean isStudentEnrolled(String studentId) {
        return enrolledStudentIds.contains(studentId);
    }

    public int getEnrollmentCount() {
        return enrolledStudentIds.size();
    }

    public double getClassAverage(String assignmentId, Map<String, Student> students) {
        Assignment assignment = assignments.stream()
                .filter(a -> a.getId().equals(assignmentId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Assignment not found: " + assignmentId));

        List<Double> scores = new ArrayList<>();
        for (String studentId : enrolledStudentIds) {
            Student student = students.get(studentId);
            if (student != null) {
                List<Student.Grade> grades = student.getGrades(id);
                Optional<Student.Grade> grade = grades.stream()
                        .filter(g -> g.getAssignmentName().equals(assignment.getName()))
                        .findFirst();
                if (grade.isPresent()) {
                    scores.add(grade.get().getPercentage());
                }
            }
        }
        if (scores.isEmpty()) {
            return 0.0;
        }
        return scores.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
    }

    public Map<String, Double> getGradeDistribution(Map<String, Student> students) {
        Map<String, Long> distribution = new LinkedHashMap<>();
        distribution.put("A", 0L);
        distribution.put("B", 0L);
        distribution.put("C", 0L);
        distribution.put("D", 0L);
        distribution.put("F", 0L);

        for (String studentId : enrolledStudentIds) {
            Student student = students.get(studentId);
            if (student != null) {
                double gpa = student.calculateGPA();
                Student.LetterGrade letter = student.getLetterGrade(gpa);
                distribution.merge(letter.name(), 1L, Long::sum);
            }
        }
        return distribution.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        e -> enrolledStudentIds.isEmpty() ? 0.0 : (double) e.getValue() / enrolledStudentIds.size() * 100,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));
    }

    public static class Assignment {
        private final String id;
        private final String name;
        private final String description;
        private final double maxScore;
        private final Date dueDate;
        private final AssignmentType type;

        public Assignment(String id, String name, String description, double maxScore, Date dueDate, AssignmentType type) {
            this.id = Objects.requireNonNull(id, "Assignment ID cannot be null");
            this.name = Objects.requireNonNull(name, "Name cannot be null");
            this.description = description;
            if (maxScore <= 0) {
                throw new IllegalArgumentException("Max score must be positive");
            }
            this.maxScore = maxScore;
            this.dueDate = dueDate;
            this.type = type != null ? type : AssignmentType.HOMEWORK;
        }

        public String getId() { return id; }
        public String getName() { return name; }
        public String getDescription() { return description; }
        public double getMaxScore() { return maxScore; }
        public Date getDueDate() { return dueDate; }
        public AssignmentType getType() { return type; }
    }

    public enum AssignmentType {
        HOMEWORK, QUIZ, MIDTERM, FINAL, PROJECT, LAB
    }
}