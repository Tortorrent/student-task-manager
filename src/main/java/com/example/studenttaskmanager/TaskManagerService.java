package com.example.studenttaskmanager;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * UI-independent application service managing task state, validation, queries, and persistence.
 */
public class TaskManagerService {
    /**
     * Snapshot of task counts for summary views.
     */
    public record TaskStats(int total, int active, int completed, int overdue) {
    }

    private TaskFileManager fileManager;
    private final List<Task> tasks = new ArrayList<>();
    private boolean dirty;

    public TaskManagerService(TaskFileManager fileManager) {
        this.fileManager = Objects.requireNonNull(fileManager, "TaskFileManager cannot be null.");
    }

    public Path getStoragePath() {
        return fileManager.getStoragePath();
    }

    public void setStoragePath(Path newPath) {
        this.fileManager = new TaskFileManager(newPath);
    }

    public boolean isDirty() {
        return dirty;
    }

    public List<Task> getAllTasks() {
        return List.copyOf(tasks);
    }

    public Optional<Task> findById(UUID id) {
        Objects.requireNonNull(id, "Task id cannot be null.");
        return tasks.stream().filter(task -> task.getId().equals(id)).findFirst();
    }

    public Task addTask(String description, String course, LocalDate dueDate, Priority priority) {
        Task created = new Task(description, course, dueDate, priority);
        tasks.add(created);
        dirty = true;
        return created;
    }

    public Task updateTask(UUID id, String description, String course, LocalDate dueDate, Priority priority) {
        int index = indexOfTask(id);
        Task updated = tasks.get(index).withDetails(description, course, dueDate, priority);
        tasks.set(index, updated);
        dirty = true;
        return updated;
    }

    public Task toggleCompleted(UUID id) {
        int index = indexOfTask(id);
        Task current = tasks.get(index);
        Task updated = current.withCompleted(!current.isCompleted());
        tasks.set(index, updated);
        dirty = true;
        return updated;
    }

    public Task setCompleted(UUID id, boolean completed) {
        int index = indexOfTask(id);
        Task current = tasks.get(index);
        if (current.isCompleted() == completed) {
            return current;
        }
        Task updated = current.withCompleted(completed);
        tasks.set(index, updated);
        dirty = true;
        return updated;
    }

    public boolean deleteTask(UUID id) {
        Objects.requireNonNull(id, "Task id cannot be null.");
        boolean removed = tasks.removeIf(task -> task.getId().equals(id));
        if (removed) {
            dirty = true;
        }
        return removed;
    }

    public int clearCompleted() {
        int before = tasks.size();
        tasks.removeIf(Task::isCompleted);
        int removedCount = before - tasks.size();
        if (removedCount > 0) {
            dirty = true;
        }
        return removedCount;
    }

    public List<Task> queryTasks(
            TaskFilter filter,
            String searchQuery,
            String courseFilter,
            TaskSortOrder sortOrder,
            LocalDate referenceDate
    ) {
        TaskFilter activeFilter = filter != null ? filter : TaskFilter.ALL;
        TaskSortOrder activeSort = sortOrder != null ? sortOrder : TaskSortOrder.DUE_DATE_ASC;
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();
        String normalizedSearch = searchQuery == null ? "" : searchQuery.trim().toLowerCase(Locale.ROOT);
        String normalizedCourse = courseFilter == null ? "" : courseFilter.trim();

        return tasks.stream()
                .filter(task -> activeFilter.matches(task, effectiveDate))
                .filter(task -> matchesSearch(task, normalizedSearch))
                .filter(task -> matchesCourse(task, normalizedCourse))
                .sorted(activeSort.getComparator())
                .toList();
    }

    public List<String> getDistinctCourses() {
        java.util.Set<String> unique = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Task task : tasks) {
            if (task.hasCourse()) {
                unique.add(task.getCourse());
            }
        }
        return List.copyOf(unique);
    }

    public TaskStats getStats(LocalDate referenceDate) {
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();
        int total = tasks.size();
        int completed = 0;
        int overdue = 0;
        for (Task task : tasks) {
            if (task.isCompleted()) {
                completed++;
            } else if (task.isOverdue(effectiveDate)) {
                overdue++;
            }
        }
        int active = total - completed;
        return new TaskStats(total, active, completed, overdue);
    }

    public void save() throws TaskStorageException {
        fileManager.saveTasks(tasks);
        dirty = false;
    }

    public TaskFileManager.LoadResult load() throws TaskStorageException {
        TaskFileManager.LoadResult result = fileManager.loadTasksWithReport();
        tasks.clear();
        tasks.addAll(result.tasks());
        dirty = result.migratedFromLegacy();
        return result;
    }

    private int indexOfTask(UUID id) {
        Objects.requireNonNull(id, "Task id cannot be null.");
        for (int i = 0; i < tasks.size(); i++) {
            if (tasks.get(i).getId().equals(id)) {
                return i;
            }
        }
        throw new NoSuchElementException("No task found with id: " + id);
    }

    private static boolean matchesSearch(Task task, String normalizedSearch) {
        if (normalizedSearch.isEmpty()) {
            return true;
        }
        return task.getDescription().toLowerCase(Locale.ROOT).contains(normalizedSearch)
                || task.getCourse().toLowerCase(Locale.ROOT).contains(normalizedSearch);
    }

    private static boolean matchesCourse(Task task, String normalizedCourse) {
        if (normalizedCourse.isEmpty()) {
            return true;
        }
        return task.getCourse().equalsIgnoreCase(normalizedCourse);
    }
}
