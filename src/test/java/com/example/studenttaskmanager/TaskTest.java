package com.example.studenttaskmanager;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaskTest {
    @Test
    void plainConstructorProvidesSensibleDefaults() {
        Task task = new Task("  Review lecture slides  ");
        assertNotNull(task.getId());
        assertEquals("Review lecture slides", task.getDescription());
        assertEquals("", task.getCourse());
        assertFalse(task.hasCourse());
        assertNull(task.getDueDate());
        assertFalse(task.hasDueDate());
        assertEquals(Priority.MEDIUM, task.getPriority());
        assertFalse(task.isCompleted());
        assertNotNull(task.getCreatedAt());
    }

    @Test
    void metadataConstructorStoresValidatedFieldsAndNullPriorityDefaultsToMedium() {
        LocalDate due = LocalDate.of(2027, 3, 15);
        Task task = new Task("Finish lab report", "  CS201 ", due, null);
        assertEquals("Finish lab report", task.getDescription());
        assertEquals("CS201", task.getCourse());
        assertTrue(task.hasCourse());
        assertEquals(due, task.getDueDate());
        assertTrue(task.hasDueDate());
        assertEquals(Priority.MEDIUM, task.getPriority());
    }

    @Test
    void rejectsNullBlankAndOverlongDescriptions() {
        assertThrows(IllegalArgumentException.class, () -> new Task(null));
        assertThrows(IllegalArgumentException.class, () -> new Task("   \t  "));
        String tooLong = "a".repeat(Task.MAX_DESCRIPTION_LENGTH + 1);
        assertThrows(IllegalArgumentException.class, () -> new Task(tooLong));
        String exactLimit = "b".repeat(Task.MAX_DESCRIPTION_LENGTH);
        assertEquals(exactLimit, new Task(exactLimit).getDescription());
    }

    @Test
    void rejectsOverlongCourseTag() {
        String tooLongCourse = "C".repeat(Task.MAX_COURSE_LENGTH + 1);
        assertThrows(IllegalArgumentException.class,
                () -> new Task("Valid task", tooLongCourse, null, Priority.LOW));
    }

    @Test
    void withCompletedAndWithDetailsPreserveIdentityAndTimestamp() {
        UUID id = UUID.randomUUID();
        Instant created = Instant.parse("2027-02-01T10:00:00Z");
        Task original = new Task(id, "Draft essay", "ENG101", LocalDate.of(2027, 2, 10),
                Priority.LOW, false, created);

        assertSame(original, original.withCompleted(false));

        Task completed = original.withCompleted(true);
        assertTrue(completed.isCompleted());
        assertEquals(id, completed.getId());
        assertEquals(created, completed.getCreatedAt());
        assertFalse(original.isCompleted());

        Task edited = completed.withDetails("Revise final essay", "ENG102",
                LocalDate.of(2027, 2, 14), Priority.HIGH);
        assertEquals(id, edited.getId());
        assertEquals(created, edited.getCreatedAt());
        assertTrue(edited.isCompleted());
        assertEquals("Revise final essay", edited.getDescription());
        assertEquals("ENG102", edited.getCourse());
        assertEquals(Priority.HIGH, edited.getPriority());
    }

    @Test
    void detectsOverdueAndDueTodayOnlyForIncompleteTasks() {
        LocalDate today = LocalDate.of(2027, 2, 10);
        Task overdue = new Task("Submit quiz", "MATH210", today.minusDays(1), Priority.HIGH);
        Task dueToday = new Task("Lab check-in", "PHY102", today, Priority.MEDIUM);
        Task upcoming = new Task("Read chapter 5", "CS201", today.plusDays(2), Priority.LOW);
        Task undated = new Task("Organize study folder");

        assertTrue(overdue.isOverdue(today));
        assertFalse(overdue.withCompleted(true).isOverdue(today));
        assertTrue(dueToday.isDueToday(today));
        assertFalse(dueToday.isOverdue(today));
        assertFalse(dueToday.withCompleted(true).isDueToday(today));
        assertFalse(upcoming.isOverdue(today));
        assertFalse(undated.isOverdue(today));
    }

    @Test
    void priorityParsesCaseInsensitivelyAndRejectsInvalidValues() {
        assertEquals(Priority.HIGH, Priority.fromString("high"));
        assertEquals(Priority.MEDIUM, Priority.fromString(" Medium "));
        assertEquals(Priority.LOW, Priority.fromString("LOW"));
        assertThrows(IllegalArgumentException.class, () -> Priority.fromString(null));
        assertThrows(IllegalArgumentException.class, () -> Priority.fromString(" "));
        assertThrows(IllegalArgumentException.class, () -> Priority.fromString("URGENT"));
    }

    @Test
    void toStringIncludesCompletionCoursePriorityAndDueDate() {
        Task task = new Task(
                UUID.randomUUID(),
                "Submit lab 2",
                "CS201",
                LocalDate.of(2027, 2, 12),
                Priority.HIGH,
                true,
                Instant.parse("2027-02-01T08:00:00Z")
        );
        assertEquals("[x] [CS201] Submit lab 2 (High, due 2027-02-12)", task.toString());
    }
}
