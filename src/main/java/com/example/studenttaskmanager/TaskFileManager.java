package com.example.studenttaskmanager;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Manages UTF-8 persistence of {@link Task} lists to a configurable filesystem path.
 *
 * <p>Writes use a sibling temporary file and atomic replacement so an interrupted save
 * cannot leave a half-written task file behind. Reads support both the structured V2 format
 * and legacy V1 plain-text line files.</p>
 */
public class TaskFileManager {
    public static final String PATH_PROPERTY = "studenttaskmanager.file";
    public static final String PATH_ENV_VAR = "STUDENT_TASK_MANAGER_FILE";
    public static final String DEFAULT_DIR_NAME = ".student-task-manager";
    public static final String DEFAULT_FILE_NAME = "tasks.tsv";

    private final Path storagePath;

    /**
     * Outcome of reading a task file, including any per-line parse warnings and legacy migration status.
     */
    public record LoadResult(List<Task> tasks, List<String> warnings, boolean migratedFromLegacy) {
        public LoadResult {
            tasks = List.copyOf(Objects.requireNonNull(tasks, "Tasks list cannot be null."));
            warnings = List.copyOf(Objects.requireNonNull(warnings, "Warnings list cannot be null."));
        }

        public boolean hasWarnings() {
            return !warnings.isEmpty();
        }
    }

    public TaskFileManager(Path storagePath) {
        this.storagePath = Objects.requireNonNull(storagePath, "Storage path cannot be null.")
                .toAbsolutePath()
                .normalize();
    }

    /**
     * Creates a {@link TaskFileManager} using the default resolved storage path.
     */
    public static TaskFileManager withDefaultPath() {
        return new TaskFileManager(resolveDefaultPath());
    }

    /**
     * Resolves the storage path from system property {@value #PATH_PROPERTY}, environment variable
     * {@value #PATH_ENV_VAR}, or {@code ~/.student-task-manager/tasks.tsv} as a fallback.
     */
    public static Path resolveDefaultPath() {
        String propPath = System.getProperty(PATH_PROPERTY);
        if (propPath != null && !propPath.isBlank()) {
            return Path.of(propPath.trim()).toAbsolutePath().normalize();
        }
        String envPath = System.getenv(PATH_ENV_VAR);
        if (envPath != null && !envPath.isBlank()) {
            return Path.of(envPath.trim()).toAbsolutePath().normalize();
        }
        return Path.of(System.getProperty("user.home"), DEFAULT_DIR_NAME, DEFAULT_FILE_NAME)
                .toAbsolutePath()
                .normalize();
    }

    public Path getStoragePath() {
        return storagePath;
    }

    public boolean storageExists() {
        return Files.exists(storagePath);
    }

    /**
     * Saves all tasks in V2 UTF-8 format, creating parent directories if needed.
     */
    public void saveTasks(List<Task> tasks) throws TaskStorageException {
        Objects.requireNonNull(tasks, "Tasks list cannot be null.");
        for (Task task : tasks) {
            if (task == null) {
                throw new IllegalArgumentException("Tasks list cannot contain null entries.");
            }
        }
        Path parent = storagePath.getParent();
        Path tempFile = null;
        try {
            if (parent != null) {
                Files.createDirectories(parent);
            }
            if (Files.isDirectory(storagePath)) {
                throw new TaskStorageException(
                        TaskStorageException.ErrorType.IO_ERROR,
                        "Storage path points to a directory: " + storagePath);
            }
            Path tempDir = parent != null ? parent : Path.of(".");
            tempFile = Files.createTempFile(tempDir, "tasks-", ".tmp");
            try (BufferedWriter writer = Files.newBufferedWriter(tempFile, StandardCharsets.UTF_8)) {
                writer.write(TaskCodec.FORMAT_HEADER);
                writer.newLine();
                for (Task task : tasks) {
                    writer.write(TaskCodec.encode(task));
                    writer.newLine();
                }
            }
            moveIntoPlace(tempFile, storagePath);
        } catch (TaskStorageException e) {
            cleanupTempFile(tempFile);
            throw e;
        } catch (IOException e) {
            cleanupTempFile(tempFile);
            throw new TaskStorageException(
                    TaskStorageException.ErrorType.IO_ERROR,
                    "Failed to save tasks to " + storagePath + ": " + e.getMessage(),
                    e);
        }
    }

    /**
     * Loads tasks and returns only the parsed list.
     */
    public List<Task> loadTasks() throws TaskStorageException {
        return loadTasksWithReport().tasks();
    }

    /**
     * Loads tasks from disk, recovering valid lines and recording malformed lines as warnings.
     *
     * @throws TaskStorageException if the file does not exist or cannot be read as UTF-8 text
     */
    public LoadResult loadTasksWithReport() throws TaskStorageException {
        if (!Files.exists(storagePath)) {
            throw new TaskStorageException(
                    TaskStorageException.ErrorType.FILE_NOT_FOUND,
                    "Task file not found: " + storagePath);
        }
        if (Files.isDirectory(storagePath)) {
            throw new TaskStorageException(
                    TaskStorageException.ErrorType.IO_ERROR,
                    "Storage path points to a directory: " + storagePath);
        }
        List<Task> tasks = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        boolean formatDetected = false;
        boolean structuredV2 = false;
        try (BufferedReader reader = Files.newBufferedReader(storagePath, StandardCharsets.UTF_8)) {
            String rawLine;
            int lineNumber = 0;
            while ((rawLine = reader.readLine()) != null) {
                lineNumber++;
                if (rawLine.isBlank()) {
                    continue;
                }
                if (!formatDetected) {
                    formatDetected = true;
                    if (TaskCodec.FORMAT_HEADER.equals(rawLine.trim())) {
                        structuredV2 = true;
                        continue;
                    }
                    structuredV2 = false;
                }
                if (structuredV2) {
                    if (rawLine.startsWith("#")) {
                        continue;
                    }
                    try {
                        tasks.add(TaskCodec.decode(rawLine));
                    } catch (IllegalArgumentException e) {
                        warnings.add("Line " + lineNumber + ": " + e.getMessage());
                    }
                } else {
                    try {
                        tasks.add(TaskCodec.decodeLegacyLine(rawLine));
                    } catch (IllegalArgumentException e) {
                        warnings.add("Line " + lineNumber + ": " + e.getMessage());
                    }
                }
            }
        } catch (IOException e) {
            throw new TaskStorageException(
                    TaskStorageException.ErrorType.IO_ERROR,
                    "Failed to read tasks from " + storagePath + ": " + e.getMessage(),
                    e);
        }
        boolean migratedFromLegacy = formatDetected && !structuredV2;
        return new LoadResult(tasks, warnings, migratedFromLegacy);
    }

    private static void moveIntoPlace(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void cleanupTempFile(Path tempFile) {
        if (tempFile == null) {
            return;
        }
        try {
            Files.deleteIfExists(tempFile);
        } catch (IOException ignored) {
            // Best-effort cleanup of temp file after an already-reported failure.
        }
    }
}
