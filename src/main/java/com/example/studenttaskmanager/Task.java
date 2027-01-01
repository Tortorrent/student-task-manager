package com.example.studenttaskmanager;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable domain model representing a single student task.
 */
public final class Task {
    public static final int MAX_DESCRIPTION_LENGTH = 200;
    public static final int MAX_COURSE_LENGTH = 32;

    private final UUID id;
    private final String description;
    private final String course;
    private final LocalDate dueDate;
    private final Priority priority;
    private final boolean completed;
    private final Instant createdAt;

    /**
     * Backward-compatible constructor for plain text tasks.
     *
     * @param description required task description
     */
    public Task(String description) {
        this(UUID.randomUUID(), description, "", null, Priority.MEDIUM, false, Instant.now());
    }

    /**
     * Creates a new incomplete task with full student metadata.
     *
     * @param description required task description
     * @param course      optional course tag (for example, "CS201")
     * @param dueDate     optional due date
     * @param priority    task priority (defaults to {@link Priority#MEDIUM} if null)
     */
    public Task(String description, String course, LocalDate dueDate, Priority priority) {
        this(UUID.randomUUID(), description, course, dueDate,
                priority != null ? priority : Priority.MEDIUM, false, Instant.now());
    }

    /**
     * Full constructor used for restoring persisted tasks and creating modified copies.
     */
    public Task(
            UUID id,
            String description,
            String course,
            LocalDate dueDate,
            Priority priority,
            boolean completed,
            Instant createdAt
    ) {
        this.id = Objects.requireNonNull(id, "Task id cannot be null.");
        this.description = validateDescription(description);
        this.course = normalizeCourse(course);
        this.dueDate = dueDate;
        this.priority = Objects.requireNonNull(priority, "Task priority cannot be null.");
        this.completed = completed;
        this.createdAt = Objects.requireNonNull(createdAt, "Task creation timestamp cannot be null.");
    }

    public static String validateDescription(String rawDescription) {
        if (rawDescription == null) {
            throw new IllegalArgumentException("Task description cannot be null.");
        }
        String trimmed = rawDescription.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Task description cannot be blank.");
        }
        if (trimmed.length() > MAX_DESCRIPTION_LENGTH) {
            throw new IllegalArgumentException(
                    "Task description cannot exceed " + MAX_DESCRIPTION_LENGTH + " characters.");
        }
        return trimmed;
    }

    public static String normalizeCourse(String rawCourse) {
        if (rawCourse == null) {
            return "";
        }
        String trimmed = rawCourse.trim();
        if (trimmed.length() > MAX_COURSE_LENGTH) {
            throw new IllegalArgumentException(
                    "Course tag cannot exceed " + MAX_COURSE_LENGTH + " characters.");
        }
        return trimmed;
    }

    public UUID getId() {
        return id;
    }

    public String getDescription() {
        return description;
    }

    public String getCourse() {
        return course;
    }

    public boolean hasCourse() {
        return !course.isEmpty();
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public boolean hasDueDate() {
        return dueDate != null;
    }

    public Priority getPriority() {
        return priority;
    }

    public boolean isCompleted() {
        return completed;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public boolean isOverdue(LocalDate referenceDate) {
        Objects.requireNonNull(referenceDate, "Reference date cannot be null.");
        return !completed && dueDate != null && dueDate.isBefore(referenceDate);
    }

    public boolean isDueToday(LocalDate referenceDate) {
        Objects.requireNonNull(referenceDate, "Reference date cannot be null.");
        return !completed && dueDate != null && dueDate.isEqual(referenceDate);
    }

    public Task withCompleted(boolean completedState) {
        if (this.completed == completedState) {
            return this;
        }
        return new Task(id, description, course, dueDate, priority, completedState, createdAt);
    }

    public Task withDetails(String newDescription, String newCourse, LocalDate newDueDate, Priority newPriority) {
        return new Task(
                id,
                newDescription,
                newCourse,
                newDueDate,
                newPriority != null ? newPriority : Priority.MEDIUM,
                completed,
                createdAt
        );
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Task other)) {
            return false;
        }
        return completed == other.completed
                && id.equals(other.id)
                && description.equals(other.description)
                && course.equals(other.course)
                && Objects.equals(dueDate, other.dueDate)
                && priority == other.priority
                && createdAt.equals(other.createdAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, description, course, dueDate, priority, completed, createdAt);
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append(completed ? "[x] " : "[ ] ");
        if (hasCourse()) {
            builder.append('[').append(course).append("] ");
        }
        builder.append(description);
        builder.append(" (").append(priority.getLabel());
        if (hasDueDate()) {
            builder.append(", due ").append(dueDate);
        }
        builder.append(')');
        return builder.toString();
    }
}
