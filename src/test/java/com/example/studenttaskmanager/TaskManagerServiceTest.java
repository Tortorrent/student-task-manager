package com.example.studenttaskmanager;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaskManagerServiceTest {
    @TempDir
    Path tempDir;

    @Test
    void crudOperationsTrackDirtyStateAndPersistCleanly() throws Exception {
        Path storage = tempDir.resolve("tasks.tsv");
        TaskManagerService service = new TaskManagerService(new TaskFileManager(storage));
        assertFalse(service.isDirty());

        Task first = service.addTask("Write unit tests", "CS201", LocalDate.of(2027, 2, 14), Priority.HIGH);
        Task second = service.addTask("Read textbook chapter 3", "MATH210", LocalDate.of(2027, 2, 18), Priority.LOW);
        assertTrue(service.isDirty());
        assertEquals(2, service.getAllTasks().size());

        Task updated = service.updateTask(first.getId(), "Write JUnit 5 test suite", "CS201",
                LocalDate.of(2027, 2, 15), Priority.MEDIUM);
        assertEquals("Write JUnit 5 test suite", updated.getDescription());
        assertEquals(Priority.MEDIUM, updated.getPriority());

        service.toggleCompleted(second.getId());
        assertTrue(service.findById(second.getId()).orElseThrow().isCompleted());

        service.save();
        assertFalse(service.isDirty());

        TaskManagerService reloadedService = new TaskManagerService(new TaskFileManager(storage));
        TaskFileManager.LoadResult loadResult = reloadedService.load();
        assertFalse(reloadedService.isDirty());
        assertEquals(2, loadResult.tasks().size());
        assertEquals("Write JUnit 5 test suite",
                reloadedService.findById(first.getId()).orElseThrow().getDescription());

        int cleared = reloadedService.clearCompleted();
        assertEquals(1, cleared);
        assertTrue(reloadedService.isDirty());
        assertEquals(1, reloadedService.getAllTasks().size());

        assertTrue(reloadedService.deleteTask(first.getId()));
        assertFalse(reloadedService.deleteTask(first.getId()));
        assertTrue(reloadedService.getAllTasks().isEmpty());
    }

    @Test
    void filtersSearchesAndSortsDeterministically() {
        TaskManagerService service = new TaskManagerService(new TaskFileManager(tempDir.resolve("query.tsv")));
        LocalDate today = LocalDate.of(2027, 2, 10);

        Task overdue = service.addTask("Submit optics lab", "PHY102", today.minusDays(2), Priority.HIGH);
        Task upcoming = service.addTask("Prepare graph quiz", "CS201", today.plusDays(3), Priority.MEDIUM);
        Task done = service.addTask("Draft essay outline", "ENG105", today.minusDays(1), Priority.LOW);
        Task undated = service.addTask("Review flashcards", "cs201", null, Priority.HIGH);
        done = service.setCompleted(done.getId(), true);

        assertEquals(List.of(overdue), service.queryTasks(TaskFilter.OVERDUE, "", "", TaskSortOrder.DUE_DATE_ASC, today));
        assertEquals(List.of(done), service.queryTasks(TaskFilter.COMPLETED, "", "", TaskSortOrder.DUE_DATE_ASC, today));
        assertEquals(3, service.queryTasks(TaskFilter.ACTIVE, "", "", TaskSortOrder.DUE_DATE_ASC, today).size());

        List<Task> csTasks = service.queryTasks(TaskFilter.ALL, "", "CS201", TaskSortOrder.PRIORITY_DESC, today);
        assertEquals(List.of(undated, upcoming), csTasks);

        List<Task> searchHits = service.queryTasks(TaskFilter.ALL, "optics", "", TaskSortOrder.DUE_DATE_ASC, today);
        assertEquals(List.of(overdue), searchHits);

        List<Task> byDueDate = service.queryTasks(TaskFilter.ACTIVE, "", "", TaskSortOrder.DUE_DATE_ASC, today);
        assertEquals(List.of(overdue, upcoming, undated), byDueDate);

        List<Task> byCourse = service.queryTasks(TaskFilter.ALL, "", "", TaskSortOrder.COURSE_ASC, today);
        assertEquals(List.of(upcoming, undated, done, overdue), byCourse);

        TaskManagerService.TaskStats stats = service.getStats(today);
        assertEquals(new TaskManagerService.TaskStats(4, 3, 1, 1), stats);

        // Case-insensitive deduplication of CS201 / cs201
        assertEquals(List.of("CS201", "ENG105", "PHY102"), service.getDistinctCourses());
    }

    @Test
    void legacyLoadMarksServiceDirtySoUserCanSaveUpgradedFormat() throws Exception {
        Path legacyFile = tempDir.resolve("old.txt");
        Files.writeString(legacyFile, "Legacy task item\n", StandardCharsets.UTF_8);

        TaskManagerService service = new TaskManagerService(new TaskFileManager(legacyFile));
        TaskFileManager.LoadResult result = service.load();
        assertTrue(result.migratedFromLegacy());
        assertTrue(service.isDirty());
    }

    @Test
    void throwsOnUnknownTaskIdForUpdateAndToggle() {
        TaskManagerService service = new TaskManagerService(new TaskFileManager(tempDir.resolve("empty.tsv")));
        UUID unknownId = UUID.randomUUID();

        assertThrows(NoSuchElementException.class,
                () -> service.updateTask(unknownId, "Updated", "", null, Priority.LOW));
        assertThrows(NoSuchElementException.class, () -> service.toggleCompleted(unknownId));
        assertThrows(NoSuchElementException.class, () -> service.setCompleted(unknownId, true));
    }
}
