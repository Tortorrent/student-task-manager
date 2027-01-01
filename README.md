# Student Task Manager

A JavaFX desktop application for organizing student coursework, deadlines, and local task persistence. Built with Java 21, JavaFX 21, Maven, and JUnit 5.

## Project background

This project started as a minimal three-class JavaFX exercise (`Task`, `TaskFileManager`, and `StudentTaskManagerApp`) that stored one task description per line in a hardcoded `tasks.txt` file. It has been refactored into a structured, testable desktop codebase with:

- Immutable domain models with validation for descriptions, course tags, priorities, due dates, and completion status
- Clear separation between JavaFX UI code and pure-Java business/persistence logic
- UTF-8, try-with-resources, atomic file persistence with configurable paths, corrupt-line recovery, and backward-compatible migration from legacy plain-text task files
- A styled desktop UI supporting editing, filtering, searching, sorting, summary counters, file switching, and unsaved-change protection
- A headless JUnit 5 test suite covering domain invariants, serialization edge cases, storage failure paths, and service queries

## Features

### Task management and metadata

- Create and edit tasks with a required description (up to 200 characters), optional course tag (for example, `CS201` or `MATH210`), optional due date, and priority (`High`, `Medium`, `Low`).
- Toggle task completion from inline row checkboxes or the action bar, delete individual tasks, or clear all completed tasks in one action.
- Track task counts at a glance in the header (`Total`, `Active`, `Done`, and `Overdue`) alongside an `Unsaved changes` indicator.

### Filtering, searching, and sorting

- Filter by status (`All`, `Active`, `Completed`, `Overdue`) and by course tag (populated automatically and deduplicated case-insensitively).
- Search live across task descriptions and course tags.
- Sort deterministically by earliest due date, highest priority, course A-Z, or most recently added.

### Safe local persistence

- Stores tasks in UTF-8 using a structured tab-separated V2 format (`# STM-FORMAT-V2`) with escape sequences for tabs, newlines, and backslashes.
- Writes to a sibling temporary file and atomically replaces the target file so interrupted saves do not corrupt existing data.
- Creates missing parent directories automatically and resolves the storage path via `--file=...`, `-Dstudenttaskmanager.file=...`, `STUDENT_TASK_MANAGER_FILE`, or `~/.student-task-manager/tasks.tsv`.
- Reads legacy V1 plain-text files (one task description per line) automatically and upgrades them to V2 on the next save.
- Skips malformed lines in V2 files without losing valid tasks, reporting line-numbered warnings in the load result and status bar.

### Desktop workflow ergonomics

- Double-click any row to edit it in the composer; press `Enter` to submit or `Delete` to remove a selected task.
- Switch task files interactively with `Choose File...` or reload from disk with unsaved-change confirmation prompts.
- Close-window guard prevents accidentally discarding edits (`Save & Exit`, `Exit Without Saving`, `Cancel`).

## Screenshots

| Main Coursework Workspace (`sample-tasks.tsv`) | Inline Edit & Overdue Tracking |
| --- | --- |
| ![Student Task Manager main desktop workspace showing sample coursework tasks, status counters, course tags, priority badges, and due dates](docs/screenshots/desktop-main-view.png) | ![Student Task Manager inline edit mode showing unsaved changes badge, overdue alert, priority sorting, and active task controls](docs/screenshots/desktop-edit-workflow.png) |

## Architecture and design

The codebase keeps JavaFX strictly at the outer UI layer so domain logic and persistence remain testable without a display server:

```text
student-task-manager/
├── .github/workflows/
│   └── ci.yml                      # GitHub Actions JDK 21 build + test workflow
├── .mvn/wrapper/
│   └── maven-wrapper.properties    # Bundled Apache Maven Wrapper config
├── docs/
│   ├── architecture.md             # Class responsibilities, storage schema, and lifecycle diagram
│   └── screenshots/                # Verified desktop UI screenshots
├── src/
│   ├── main/
│   │   ├── java/com/example/studenttaskmanager/
│   │   │   ├── Launcher.java               # Standard classpath entry point
│   │   │   ├── Priority.java               # Urgency enum with labels, weights, and parser
│   │   │   ├── StudentTaskManagerApp.java  # JavaFX Application, layout, and UI event wiring
│   │   │   ├── Task.java                   # Immutable, validated task domain entity
│   │   │   ├── TaskCodec.java              # Escape-safe V2 serializer and legacy V1 parser
│   │   │   ├── TaskFileManager.java        # UTF-8 atomic file I/O and load reporting
│   │   │   ├── TaskFilter.java             # Status filter predicates
│   │   │   ├── TaskListCell.java           # Custom JavaFX ListCell with checkbox and badges
│   │   │   ├── TaskManagerService.java     # UI-free CRUD, query, stats, and dirty tracking
│   │   │   ├── TaskSortOrder.java          # Deterministic sort comparators
│   │   │   └── TaskStorageException.java   # Typed storage exception (missing file vs I/O error)
│   │   └── resources/
│   │       ├── com/example/studenttaskmanager/
│   │       │   └── styles.css              # Application stylesheet
│   │       └── sample-data/
│   │           ├── sample-tasks.tsv        # Synthetic V2 fixture
│   │           └── sample-tasks-legacy.txt # Synthetic V1 fixture for migration testing
│   └── test/
│       └── java/com/example/studenttaskmanager/
│           ├── TaskCodecTest.java
│           ├── TaskFileManagerTest.java
│           ├── TaskManagerServiceTest.java
│           └── TaskTest.java
├── LICENSE
├── mvnw
├── mvnw.cmd
├── pom.xml
└── run.bat
```

### Lifecycle summary

- **Startup:** `StudentTaskManagerApp` resolves the configured file path and asks `TaskManagerService` to load tasks. Missing files start cleanly with an empty list; legacy files load with a migration notice; partial corruption recovers valid rows and surfaces skipped-line warnings.
- **Editing:** Adding, editing, toggling, or deleting a task validates invariants inside `Task`, updates `TaskManagerService`, sets the dirty flag, and refreshes the projected `ListView`, course dropdown, and header counters.
- **Saving and reloading:** Clicking `Save` delegates to `TaskFileManager.saveTasks`, which writes a UTF-8 temp file and moves it into place atomically. `Reload` and `Choose File...` guard against discarding unsaved edits before reading fresh state from disk.

See [docs/architecture.md](docs/architecture.md) for the full lifecycle flowchart and storage format specification.

## Sample workflow

Two synthetic sample files live under `src/main/resources/sample-data/` so you can try the app or inspect the on-disk format immediately.

### Example 1: V2 structured file (`sample-tasks.tsv`)

```text
# STM-FORMAT-V2
11111111-1111-4111-8111-111111111101	false	HIGH	2027-02-12	CS201	2027-02-01T09:00:00Z	Implement binary search tree balancing lab
11111111-1111-4111-8111-111111111102	false	MEDIUM	2027-02-15	MATH210	2027-02-01T09:15:00Z	Complete linear algebra eigenvalue worksheet
11111111-1111-4111-8111-111111111103	true	LOW	2027-02-05	ENG105	2027-01-29T14:30:00Z	Submit technical writing draft outline
11111111-1111-4111-8111-111111111104	false	HIGH	2027-02-10	PHY102	2027-02-02T11:00:00Z	Prepare optics lab error-analysis tables
11111111-1111-4111-8111-111111111105	false	LOW		STUDY	2027-02-02T16:45:00Z	Organize midterm revision flashcards
```

In a typical session:

1. Launch the app against a copy of `sample-tasks.tsv`. The header displays `Total: 5`, `Active: 4`, `Done: 1`, plus any overdue count based on the current date.
2. Filter by `CS201` or search `lab` to narrow down upcoming coursework.
3. Add a new task (for example, `Finish OS thread synchronization quiz`, course `CS305`, priority `High`, due date next Friday). The `Unsaved changes` pill appears.
4. Check off `Prepare optics lab error-analysis tables`, click `Clear Completed`, and press `Save` to persist the updated V2 file.

### Example 2: Upgrading a legacy V1 file (`sample-tasks-legacy.txt`)

```text
Review database normalization slides
Finish calculus problem set 4
Email lab group about Friday demo
```

Opening this file loads all three entries with default `Medium` priority, marks the session as having unsaved format changes, and displays a status notice. Clicking `Save` rewrites the file in V2 format while preserving every task description.

## Quick start

### Prerequisites

- JDK 21 or newer
- Apache Maven 3.9+ (optional: the bundled Maven Wrapper `./mvnw` / `mvnw.cmd` downloads Maven automatically if not installed globally)

JavaFX 21 platform artifacts are pulled automatically by Maven through `org.openjfx:javafx-controls`, so no separate JavaFX SDK download is needed.

### Windows one-click launcher (`run.bat`)

```bat
run.bat demo      # Launch with a copy of sample-tasks.tsv
run.bat run       # Launch with default storage (~/.student-task-manager/tasks.tsv)
run.bat shortcut  # Create a Windows Desktop icon shortcut (no console window)
run.bat test      # Run all 24 headless JUnit 5 tests
run.bat build     # Compile and package the JAR
```

### Run unit tests

```bash
./mvnw test
# or with global Maven:
mvn test
```

### Build and compile

```bash
./mvnw clean compile
```

### Launch the JavaFX application

Using the default storage path (`~/.student-task-manager/tasks.tsv`):

```bash
./mvnw javafx:run
```

Using a custom task file path (for example, a copy of the bundled sample data):

```bash
cp src/main/resources/sample-data/sample-tasks.tsv /tmp/demo-tasks.tsv
./mvnw javafx:run -Dstudenttaskmanager.file=/tmp/demo-tasks.tsv
```

You can also point to a file with the `STUDENT_TASK_MANAGER_FILE` environment variable or launch `com.example.studenttaskmanager.Launcher` directly from an IDE configured with JDK 21.

### Notes on running JavaFX locally

- Running `mvn javafx:run` requires a desktop graphical environment (Windows, macOS, or Linux with X11/Wayland).
- Unit tests (`mvn test`) run completely headlessly without JavaFX initialization and work cleanly in CI pipelines.

## Roadmap

- Keyboard shortcuts (`Ctrl+S` save, `Ctrl+F` search focus, `Ctrl+N` new task focus)
- Optional JSON/CSV export and iCalendar (`.ics`) deadline export
- Recurring weekly study tasks and reminder notifications
- UI smoke tests with TestFX in a virtual framebuffer (Xvfb) CI job
- Dark theme toggle stored in user preferences

## License

MIT. See [LICENSE](LICENSE).
