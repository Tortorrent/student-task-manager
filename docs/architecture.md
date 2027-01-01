# Architecture and data-flow lifecycle

This document explains how the application separates UI code, business logic, and file persistence, and traces how data moves through the system from startup to shutdown.

## Package layout

All source classes live under `com.example.studenttaskmanager`:

| Class | Layer | Responsibility |
| --- | --- | --- |
| `Task` | Domain | Immutable task model holding `id`, `description`, `course` tag, `dueDate`, `priority`, `completed` state, and `createdAt` timestamp, with constructor validation. |
| `Priority` | Domain | Urgency enum (`HIGH`, `MEDIUM`, `LOW`) with display labels, sort weights, and case-insensitive parsing. |
| `TaskFilter` | Query | Status filter predicates (`ALL`, `ACTIVE`, `COMPLETED`, `OVERDUE`). |
| `TaskSortOrder` | Query | Deterministic comparators for due date, priority, course, and creation time. |
| `TaskCodec` | Persistence | Escape-safe tab-separated V2 encoding/decoding plus legacy V1 single-line decoding. |
| `TaskStorageException` | Persistence | Checked `IOException` subclass classifying missing files (`FILE_NOT_FOUND`) separately from read/write failures (`IO_ERROR`). |
| `TaskFileManager` | Persistence | UTF-8 try-with-resources file I/O, configurable storage path resolution, atomic temp-file writes, legacy format detection, and malformed-line recovery. |
| `TaskManagerService` | Application | UI-free state coordinator handling CRUD operations, filtering, searching, sorting, summary stats, dirty tracking, and persistence calls. |
| `TaskListCell` | UI | Custom JavaFX `ListCell<Task>` displaying a completion checkbox, description text, and styled course, priority, and due-date badges. |
| `StudentTaskManagerApp` | UI | Main JavaFX `Application` managing layout, form actions, file selection, status feedback, and unsaved-change confirmation dialogs. |
| `Launcher` | Entry point | Non-Application `main` wrapper for running from standard classpaths and IDEs. |

## Design boundaries

The original version kept raw lists, file I/O calls, and input validation directly inside JavaFX button handlers. In the upgraded design:

- `StudentTaskManagerApp` and `TaskListCell` contain all JavaFX imports and control wiring.
- `TaskManagerService`, `Task`, `TaskCodec`, and `TaskFileManager` use only the Java standard library. Every rule, edge case, and I/O failure path runs under JUnit 5 in a headless environment without starting the JavaFX toolkit.
- `Task` is immutable. Toggling completion or editing fields produces a new `Task` instance with the same UUID and `createdAt` timestamp, so UI updates and persistence snapshots never observe partially mutated objects.

```mermaid
flowchart LR
    Launcher["Launcher"] --> App["StudentTaskManagerApp"]
    App --> Cell["TaskListCell"]
    App --> Service["TaskManagerService"]
    Service --> Task["Task & Priority"]
    Service --> Query["TaskFilter & TaskSortOrder"]
    Service --> FileMgr["TaskFileManager"]
    FileMgr --> Codec["TaskCodec"]
    FileMgr --> Disk["Atomic UTF-8 TSV File"]
```

## UI and data-flow lifecycle

### 1. Startup load

When the app launches, `resolveInitialFileManager()` determines the target path in this order:

1. `--file=/path/to/tasks.tsv` passed as a JavaFX named CLI argument.
2. JVM system property `-Dstudenttaskmanager.file=/path/to/tasks.tsv`.
3. Environment variable `STUDENT_TASK_MANAGER_FILE`.
4. Fallback default at `~/.student-task-manager/tasks.tsv`.

`TaskManagerService.load()` calls `TaskFileManager.loadTasksWithReport()`. If the file does not exist yet, `TaskStorageException` with `ErrorType.FILE_NOT_FOUND` is caught cleanly and the UI starts empty with an informational prompt. If the file exists, `TaskFileManager` reads it as UTF-8 inside a try-with-resources block.

### 2. Mutation and view projection

Every mutation (add, edit, checkbox toggle, delete, clear completed) goes through `TaskManagerService`:

- Description trimming, non-blank checks, and length caps (200 chars for description, 32 chars for course tag) run inside `Task`. Validation errors surface directly in the status bar without altering existing state.
- Valid mutations update the service's backing list and set `dirty = true`, revealing the `Unsaved changes` indicator in the header.
- The visible `ListView` is computed through `queryTasks(filter, searchQuery, courseFilter, sortOrder, today)` so filtering, searching, and sorting never alter the underlying saved order or drop tasks.

### 3. Atomic persistence and reload

When the user saves:

1. `TaskFileManager.saveTasks` creates missing parent directories.
2. It writes the `# STM-FORMAT-V2` header and all encoded task lines to a sibling temporary file using UTF-8 inside try-with-resources.
3. It replaces the destination file via `Files.move(..., REPLACE_EXISTING, ATOMIC_MOVE)` with a fallback to `REPLACE_EXISTING` on filesystems without atomic rename.
4. If any step throws an `IOException`, the temporary file is deleted and a `TaskStorageException` is propagated to the status bar.

On reload or when switching files with `Choose File...`, the app prompts for confirmation if `service.isDirty()` is true. Closing the window with unsaved changes opens a three-way dialog (`Save & Exit`, `Exit Without Saving`, `Cancel`).

## Storage format and legacy migration

### V2 structured TSV format

```text
# STM-FORMAT-V2
<uuid>\t<completed>\t<priority>\t<dueDate>\t<course>\t<createdAt>\t<description>
```

- `uuid` is a standard UUID string.
- `completed` is strictly `true` or `false`.
- `priority` is `HIGH`, `MEDIUM`, or `LOW`.
- `dueDate` is an ISO-8601 date (`YYYY-MM-DD`) or empty when unset.
- `course` and `description` are UTF-8 strings with `\`, tab, `\n`, and `\r` escaped by `TaskCodec`.
- `createdAt` is an ISO-8601 UTC `Instant`.

### Legacy V1 migration

If the first non-blank line in a file is not `# STM-FORMAT-V2`, `TaskFileManager` treats every non-blank line as a legacy plain-text description and wraps it via `TaskCodec.decodeLegacyLine` (`Priority.MEDIUM`, incomplete, empty course, no due date). `LoadResult.migratedFromLegacy()` is set to `true`, which also marks `TaskManagerService` as dirty so the user gets a clear status notice and can save in V2 format on the next save.

### Malformed line recovery

In V2 mode, individual broken lines (wrong column count, bad UUID, invalid date, or bad escape sequence) do not discard valid tasks. Each invalid line is skipped and recorded with its 1-based line number in `LoadResult.warnings()`, and the UI reports how many lines were skipped.
