package com.example.studenttaskmanager;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaskFileManagerTest {
    @TempDir
    Path tempDir;

    @Test
    void savesAndReloadsTasksCreatingParentDirectories() throws Exception {
        Path nestedFile = tempDir.resolve("nested/storage/tasks.tsv");
        TaskFileManager manager = new TaskFileManager(nestedFile);
        List<Task> tasks = List.of(
                new Task(
                        UUID.fromString("11111111-1111-4111-8111-111111111101"),
                        "Implement graph traversal lab",
                        "CS201",
                        LocalDate.of(2027, 2, 18),
                        Priority.HIGH,
                        false,
                        Instant.parse("2027-02-01T10:00:00Z")
                ),
                new Task(
                        UUID.fromString("11111111-1111-4111-8111-111111111102"),
                        "Summarize résumé workshop notes - UTF-8 check",
                        "CAREER",
                        null,
                        Priority.LOW,
                        true,
                        Instant.parse("2027-02-02T11:30:00Z")
                )
        );

        manager.saveTasks(tasks);
        assertTrue(manager.storageExists());

        TaskFileManager.LoadResult result = manager.loadTasksWithReport();
        assertEquals(tasks, result.tasks());
        assertFalse(result.hasWarnings());
        assertFalse(result.migratedFromLegacy());
    }

    @Test
    void throwsTypedMissingFileExceptionWhenFileDoesNotExist() {
        TaskFileManager manager = new TaskFileManager(tempDir.resolve("missing.tsv"));
        TaskStorageException ex = assertThrows(TaskStorageException.class, manager::loadTasksWithReport);
        assertTrue(ex.isMissingFile());
        assertEquals(TaskStorageException.ErrorType.FILE_NOT_FOUND, ex.getErrorType());
    }

    @Test
    void migratesLegacyPlainTextFileAndUpgradesOnSave() throws Exception {
        Path legacyFile = tempDir.resolve("legacy-tasks.txt");
        Files.writeString(legacyFile, """
                Complete calculus homework

                  Study operating systems chapter 4
                """, StandardCharsets.UTF_8);

        TaskFileManager manager = new TaskFileManager(legacyFile);
        TaskFileManager.LoadResult result = manager.loadTasksWithReport();
        assertTrue(result.migratedFromLegacy());
        assertFalse(result.hasWarnings());
        assertEquals(2, result.tasks().size());
        assertEquals("Complete calculus homework", result.tasks().get(0).getDescription());
        assertEquals("Study operating systems chapter 4", result.tasks().get(1).getDescription());

        manager.saveTasks(result.tasks());
        TaskFileManager.LoadResult reloaded = manager.loadTasksWithReport();
        assertFalse(reloaded.migratedFromLegacy());
        assertEquals(result.tasks(), reloaded.tasks());
    }

    @Test
    void recoversValidTasksAndReportsWarningsForCorruptLines() throws Exception {
        Path corruptFile = tempDir.resolve("corrupt.tsv");
        String content = String.join("\n",
                TaskCodec.FORMAT_HEADER,
                "# comment line should be ignored",
                "11111111-1111-4111-8111-111111111101\tfalse\tHIGH\t2027-02-20\tCS201\t2027-02-01T09:00:00Z\tValid task one",
                "bad-line-with-missing-columns",
                "not-a-uuid\tfalse\tLOW\t\tENG105\t2027-02-01T09:00:00Z\tBad UUID task",
                "11111111-1111-4111-8111-111111111102\ttrue\tMEDIUM\t\tMATH210\t2027-02-02T09:00:00Z\tValid task two"
        );
        Files.writeString(corruptFile, content, StandardCharsets.UTF_8);

        TaskFileManager manager = new TaskFileManager(corruptFile);
        TaskFileManager.LoadResult result = manager.loadTasksWithReport();
        assertFalse(result.migratedFromLegacy());
        assertEquals(2, result.tasks().size());
        assertEquals(2, result.warnings().size());
        assertTrue(result.warnings().get(0).contains("Line 4"));
        assertTrue(result.warnings().get(1).contains("Line 5"));
    }

    @Test
    void handlesEmptyFileCleanly() throws Exception {
        Path emptyFile = tempDir.resolve("empty.tsv");
        Files.writeString(emptyFile, "   \n\n", StandardCharsets.UTF_8);

        TaskFileManager manager = new TaskFileManager(emptyFile);
        TaskFileManager.LoadResult result = manager.loadTasksWithReport();
        assertTrue(result.tasks().isEmpty());
        assertFalse(result.hasWarnings());
        assertFalse(result.migratedFromLegacy());
    }

    @Test
    void failsCleanlyOnInvalidUtf8BytesAndDirectoryPath() throws Exception {
        Path binaryFile = tempDir.resolve("invalid-utf8.tsv");
        Files.write(binaryFile, new byte[]{(byte) 0xFF, (byte) 0xFE, (byte) 0xFD});

        TaskFileManager binaryManager = new TaskFileManager(binaryFile);
        TaskStorageException binaryEx = assertThrows(TaskStorageException.class, binaryManager::loadTasksWithReport);
        assertFalse(binaryEx.isMissingFile());
        assertEquals(TaskStorageException.ErrorType.IO_ERROR, binaryEx.getErrorType());

        TaskFileManager dirManager = new TaskFileManager(tempDir);
        TaskStorageException loadDirEx = assertThrows(TaskStorageException.class, dirManager::loadTasksWithReport);
        assertEquals(TaskStorageException.ErrorType.IO_ERROR, loadDirEx.getErrorType());

        TaskStorageException saveDirEx = assertThrows(TaskStorageException.class,
                () -> dirManager.saveTasks(List.of()));
        assertEquals(TaskStorageException.ErrorType.IO_ERROR, saveDirEx.getErrorType());
    }

    @Test
    void resolvesDefaultPathFromSystemProperty() {
        String previous = System.getProperty(TaskFileManager.PATH_PROPERTY);
        Path customPath = tempDir.resolve("custom-tasks.tsv");
        try {
            System.setProperty(TaskFileManager.PATH_PROPERTY, customPath.toString());
            assertEquals(customPath.toAbsolutePath().normalize(), TaskFileManager.resolveDefaultPath());
        } finally {
            if (previous == null) {
                System.clearProperty(TaskFileManager.PATH_PROPERTY);
            } else {
                System.setProperty(TaskFileManager.PATH_PROPERTY, previous);
            }
        }
    }

    @Test
    void bundledSampleFixturesLoadWithoutWarnings() throws Exception {
        Path v2Sample = copyResourceToTemp("/sample-data/sample-tasks.tsv", "sample-tasks.tsv");
        TaskFileManager.LoadResult v2Result = new TaskFileManager(v2Sample).loadTasksWithReport();
        assertEquals(5, v2Result.tasks().size());
        assertFalse(v2Result.hasWarnings());
        assertFalse(v2Result.migratedFromLegacy());

        Path legacySample = copyResourceToTemp("/sample-data/sample-tasks-legacy.txt", "sample-tasks-legacy.txt");
        TaskFileManager.LoadResult legacyResult = new TaskFileManager(legacySample).loadTasksWithReport();
        assertEquals(3, legacyResult.tasks().size());
        assertFalse(legacyResult.hasWarnings());
        assertTrue(legacyResult.migratedFromLegacy());
    }

    private Path copyResourceToTemp(String resourcePath, String fileName) throws IOException {
        Path target = tempDir.resolve(fileName);
        try (InputStream in = getClass().getResourceAsStream(resourcePath)) {
            assertTrue(in != null, "Expected test resource to exist: " + resourcePath);
            Files.copy(in, target);
        }
        return target;
    }
}
