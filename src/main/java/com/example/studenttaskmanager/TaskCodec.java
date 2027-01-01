package com.example.studenttaskmanager;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Objects;
import java.util.UUID;

/**
 * Serializes and deserializes {@link Task} instances to and from line-oriented UTF-8 records.
 *
 * <p>V2 records use seven tab-separated fields:
 * {@code id\tcompleted\tpriority\tdueDate\tcourse\tcreatedAt\tdescription}.
 * Special characters ({@code \}, tab, CR, LF) are escaped so every record fits on one line.
 * Legacy V1 files (one plain task description per line, without the V2 header) are also supported.</p>
 */
public final class TaskCodec {
    public static final String FORMAT_HEADER = "# STM-FORMAT-V2";
    private static final int EXPECTED_COLUMNS = 7;

    private TaskCodec() {
    }

    public static String encode(Task task) {
        Objects.requireNonNull(task, "Task cannot be null.");
        String dueDateToken = task.hasDueDate() ? task.getDueDate().toString() : "";
        return String.join("\t",
                task.getId().toString(),
                Boolean.toString(task.isCompleted()),
                task.getPriority().name(),
                dueDateToken,
                escape(task.getCourse()),
                task.getCreatedAt().toString(),
                escape(task.getDescription())
        );
    }

    public static Task decode(String line) {
        if (line == null || line.isBlank()) {
            throw new IllegalArgumentException("Record line cannot be blank.");
        }
        String[] fields = line.split("\t", -1);
        if (fields.length != EXPECTED_COLUMNS) {
            throw new IllegalArgumentException(
                    "Expected " + EXPECTED_COLUMNS + " tab-separated fields but found " + fields.length + ".");
        }
        UUID id = parseUuid(fields[0]);
        boolean completed = parseStrictBoolean(fields[1]);
        Priority priority = Priority.fromString(fields[2]);
        LocalDate dueDate = parseOptionalDate(fields[3]);
        String course = unescape(fields[4]);
        Instant createdAt = parseInstant(fields[5]);
        String description = unescape(fields[6]);
        return new Task(id, description, course, dueDate, priority, completed, createdAt);
    }

    public static Task decodeLegacyLine(String line) {
        if (line == null || line.isBlank()) {
            throw new IllegalArgumentException("Legacy task line cannot be blank.");
        }
        return new Task(line.trim());
    }

    static String escape(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '\\' -> out.append("\\\\");
                case '\t' -> out.append("\\t");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                default -> out.append(ch);
            }
        }
        return out.toString();
    }

    static String unescape(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch != '\\') {
                out.append(ch);
                continue;
            }
            if (i + 1 >= value.length()) {
                throw new IllegalArgumentException("Trailing escape character in field.");
            }
            char next = value.charAt(++i);
            switch (next) {
                case '\\' -> out.append('\\');
                case 't' -> out.append('\t');
                case 'n' -> out.append('\n');
                case 'r' -> out.append('\r');
                default -> throw new IllegalArgumentException("Invalid escape sequence: \\" + next);
            }
        }
        return out.toString();
    }

    private static UUID parseUuid(String raw) {
        try {
            return UUID.fromString(raw.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid task UUID: " + raw, e);
        }
    }

    private static boolean parseStrictBoolean(String raw) {
        String trimmed = raw.trim();
        if ("true".equalsIgnoreCase(trimmed)) {
            return true;
        }
        if ("false".equalsIgnoreCase(trimmed)) {
            return false;
        }
        throw new IllegalArgumentException("Invalid completion flag: " + raw);
    }

    private static LocalDate parseOptionalDate(String raw) {
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(trimmed);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid ISO due date: " + raw, e);
        }
    }

    private static Instant parseInstant(String raw) {
        try {
            return Instant.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid creation timestamp: " + raw, e);
        }
    }
}
