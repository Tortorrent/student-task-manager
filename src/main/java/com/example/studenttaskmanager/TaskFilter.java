package com.example.studenttaskmanager;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Status filter applied to the visible task list.
 */
public enum TaskFilter {
    ALL("All"),
    ACTIVE("Active"),
    COMPLETED("Completed"),
    OVERDUE("Overdue");

    private final String label;

    TaskFilter(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean matches(Task task, LocalDate referenceDate) {
        Objects.requireNonNull(task, "Task cannot be null.");
        Objects.requireNonNull(referenceDate, "Reference date cannot be null.");
        return switch (this) {
            case ALL -> true;
            case ACTIVE -> !task.isCompleted();
            case COMPLETED -> task.isCompleted();
            case OVERDUE -> task.isOverdue(referenceDate);
        };
    }

    @Override
    public String toString() {
        return label;
    }
}
