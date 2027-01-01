package com.example.studenttaskmanager;

import java.time.LocalDate;
import java.util.Comparator;

/**
 * Deterministic sorting modes for displaying student tasks.
 */
public enum TaskSortOrder {
    DUE_DATE_ASC(
            "Due Date (Earliest)",
            Comparator.comparing(Task::getDueDate, Comparator.nullsLast(LocalDate::compareTo))
                    .thenComparing(Comparator.comparingInt((Task t) -> t.getPriority().getWeight()).reversed())
                    .thenComparing(Task::getDescription, String.CASE_INSENSITIVE_ORDER)
    ),
    PRIORITY_DESC(
            "Priority (Highest)",
            Comparator.comparingInt((Task t) -> t.getPriority().getWeight()).reversed()
                    .thenComparing(Task::getDueDate, Comparator.nullsLast(LocalDate::compareTo))
                    .thenComparing(Task::getDescription, String.CASE_INSENSITIVE_ORDER)
    ),
    COURSE_ASC(
            "Course (A-Z)",
            Comparator.comparing((Task t) -> t.hasCourse() ? 0 : 1)
                    .thenComparing(Task::getCourse, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(Task::getDueDate, Comparator.nullsLast(LocalDate::compareTo))
                    .thenComparing(Task::getDescription, String.CASE_INSENSITIVE_ORDER)
    ),
    NEWEST_FIRST(
            "Recently Added",
            Comparator.comparing(Task::getCreatedAt).reversed()
                    .thenComparing(Task::getDescription, String.CASE_INSENSITIVE_ORDER)
    );

    private final String label;
    private final Comparator<Task> comparator;

    TaskSortOrder(String label, Comparator<Task> comparator) {
        this.label = label;
        this.comparator = comparator;
    }

    public String getLabel() {
        return label;
    }

    public Comparator<Task> getComparator() {
        return comparator;
    }

    @Override
    public String toString() {
        return label;
    }
}
