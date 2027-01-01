package com.example.studenttaskmanager;

import java.util.Locale;

/**
 * Urgency level assigned to a student task.
 */
public enum Priority {
    HIGH("High", 3),
    MEDIUM("Medium", 2),
    LOW("Low", 1);

    private final String label;
    private final int weight;

    Priority(String label, int weight) {
        this.label = label;
        this.weight = weight;
    }

    public String getLabel() {
        return label;
    }

    public int getWeight() {
        return weight;
    }

    /**
     * Parses a priority name in a case-insensitive manner.
     *
     * @param raw priority token such as "HIGH", "medium", or "Low"
     * @return matching {@link Priority}
     * @throws IllegalArgumentException if the input is null, blank, or unrecognized
     */
    public static Priority fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Priority cannot be blank.");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (Priority priority : values()) {
            if (priority.name().equals(normalized) || priority.label.toUpperCase(Locale.ROOT).equals(normalized)) {
                return priority;
            }
        }
        throw new IllegalArgumentException("Unknown priority: " + raw);
    }

    @Override
    public String toString() {
        return label;
    }
}
