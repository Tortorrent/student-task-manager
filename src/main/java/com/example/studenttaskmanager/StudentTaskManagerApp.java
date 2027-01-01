package com.example.studenttaskmanager;

import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * JavaFX desktop client for managing student tasks with local UTF-8 persistence.
 */
public class StudentTaskManagerApp extends Application {
    private static final String ALL_COURSES_LABEL = "All Courses";
    private static final String STYLESHEET_PATH = "/com/example/studenttaskmanager/styles.css";
    private static final String[] ICON_RESOURCE_PATHS = {
            "/com/example/studenttaskmanager/icons/app-icon-32.png",
            "/com/example/studenttaskmanager/icons/app-icon-64.png",
            "/com/example/studenttaskmanager/icons/app-icon-256.png"
    };

    private Stage primaryStage;
    private TaskManagerService service;

    private final ListView<Task> taskListView = new ListView<>();
    private final TextField descriptionField = new TextField();
    private final TextField courseField = new TextField();
    private final DatePicker dueDatePicker = new DatePicker();
    private final ComboBox<com.example.studenttaskmanager.Priority> priorityCombo = new ComboBox<>();
    private final Button submitButton = new Button("Add Task");
    private final Button cancelEditButton = new Button("Cancel");

    private final TextField searchField = new TextField();
    private final ComboBox<TaskFilter> filterCombo = new ComboBox<>();
    private final ComboBox<String> courseFilterCombo = new ComboBox<>();
    private final ComboBox<TaskSortOrder> sortCombo = new ComboBox<>();
    private final Button clearCompletedButton = new Button("Clear Completed");

    private final Button toggleDoneButton = new Button("Toggle Done");
    private final Button editButton = new Button("Edit");
    private final Button deleteButton = new Button("Delete");
    private final Button saveButton = new Button("Save");
    private final Button reloadButton = new Button("Reload");
    private final Button openFileButton = new Button("Choose File...");

    private final Label storagePathLabel = new Label();
    private final Label unsavedBadge = new Label("Unsaved changes");
    private final Label totalStatLabel = new Label();
    private final Label activeStatLabel = new Label();
    private final Label completedStatLabel = new Label();
    private final Label overdueStatLabel = new Label();
    private final Label statusLabel = new Label();
    private final Label emptyStateLabel = new Label();

    private UUID editingTaskId;
    private boolean updatingCourseFilter;

    private enum StatusTone {
        INFO("status-info"),
        SUCCESS("status-success"),
        WARNING("status-warning"),
        ERROR("status-error");

        private final String styleClass;

        StatusTone(String styleClass) {
            this.styleClass = styleClass;
        }
    }

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        service = new TaskManagerService(resolveInitialFileManager());

        BorderPane root = new BorderPane();
        root.getStyleClass().add("app-root");
        root.setPadding(new Insets(18));

        VBox topSection = new VBox(12, buildHeader(), buildComposerCard(), buildFilterToolbar());
        root.setTop(topSection);
        BorderPane.setMargin(topSection, new Insets(0, 0, 12, 0));

        configureTaskListView();
        root.setCenter(taskListView);

        VBox bottomSection = new VBox(10, buildActionBar(stage), buildStatusBar());
        root.setBottom(bottomSection);
        BorderPane.setMargin(bottomSection, new Insets(12, 0, 0, 0));

        Scene scene = new Scene(root, 860, 640);
        URL cssUrl = getClass().getResource(STYLESHEET_PATH);
        if (cssUrl != null) {
            scene.getStylesheets().add(cssUrl.toExternalForm());
        }

        stage.setTitle("Student Task Manager");
        applyWindowIcons(stage);
        stage.setMinWidth(720);
        stage.setMinHeight(520);
        stage.setScene(scene);
        stage.setOnCloseRequest(event -> {
            if (!confirmCloseIfUnsaved()) {
                event.consume();
            }
        });

        loadInitialTasks();
        refreshView();
        stage.show();
    }

    private void applyWindowIcons(Stage stage) {
        for (String path : ICON_RESOURCE_PATHS) {
            try (InputStream stream = getClass().getResourceAsStream(path)) {
                if (stream != null) {
                    stage.getIcons().add(new Image(stream));
                }
            } catch (Exception ignored) {
                // Non-fatal: continue with remaining icon sizes or default OS icon.
            }
        }
    }

    private TaskFileManager resolveInitialFileManager() {
        Parameters params = getParameters();
        if (params != null && params.getNamed().containsKey("file")) {
            String fileArg = params.getNamed().get("file");
            if (fileArg != null && !fileArg.isBlank()) {
                return new TaskFileManager(Path.of(fileArg.trim()));
            }
        }
        return TaskFileManager.withDefaultPath();
    }

    private VBox buildHeader() {
        Label title = new Label("Student Task Manager");
        title.getStyleClass().add("app-title");

        storagePathLabel.getStyleClass().add("storage-subtitle");

        unsavedBadge.getStyleClass().addAll("badge", "badge-unsaved");
        unsavedBadge.setVisible(false);
        unsavedBadge.setManaged(false);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox statsRow = new HBox(8, totalStatLabel, activeStatLabel, completedStatLabel, overdueStatLabel);
        statsRow.setAlignment(Pos.CENTER_RIGHT);

        totalStatLabel.getStyleClass().addAll("stat-chip", "stat-total");
        activeStatLabel.getStyleClass().addAll("stat-chip", "stat-active");
        completedStatLabel.getStyleClass().addAll("stat-chip", "stat-completed");
        overdueStatLabel.getStyleClass().addAll("stat-chip", "stat-overdue");

        HBox titleRow = new HBox(10, title, unsavedBadge, spacer, statsRow);
        titleRow.setAlignment(Pos.CENTER_LEFT);

        return new VBox(4, titleRow, storagePathLabel);
    }

    private VBox buildComposerCard() {
        descriptionField.setPromptText("Task description (e.g., Complete Data Structures lab 4)");
        descriptionField.setOnAction(event -> handleSubmitTask());
        HBox.setHgrow(descriptionField, Priority.ALWAYS);

        courseField.setPromptText("Course (e.g., CS201)");
        courseField.setPrefWidth(135);
        courseField.setOnAction(event -> handleSubmitTask());

        dueDatePicker.setPromptText("Due date");
        dueDatePicker.setPrefWidth(145);

        priorityCombo.setItems(FXCollections.observableArrayList(com.example.studenttaskmanager.Priority.values()));
        priorityCombo.setValue(com.example.studenttaskmanager.Priority.MEDIUM);
        priorityCombo.setPrefWidth(115);

        submitButton.getStyleClass().add("btn-primary");
        submitButton.setOnAction(event -> handleSubmitTask());

        cancelEditButton.getStyleClass().add("btn-secondary");
        cancelEditButton.setVisible(false);
        cancelEditButton.setManaged(false);
        cancelEditButton.setOnAction(event -> {
            exitEditMode();
            setStatus("Edit cancelled.", StatusTone.INFO);
        });

        HBox inputsRow = new HBox(8, descriptionField, courseField, dueDatePicker, priorityCombo, submitButton, cancelEditButton);
        inputsRow.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(6, inputsRow);
        card.getStyleClass().add("card");
        card.setPadding(new Insets(12));
        return card;
    }

    private HBox buildFilterToolbar() {
        searchField.setPromptText("Search tasks or courses...");
        searchField.textProperty().addListener((obs, oldVal, newVal) -> refreshTaskListOnly());
        HBox.setHgrow(searchField, Priority.ALWAYS);

        filterCombo.setItems(FXCollections.observableArrayList(TaskFilter.values()));
        filterCombo.setValue(TaskFilter.ALL);
        filterCombo.valueProperty().addListener((obs, oldVal, newVal) -> refreshTaskListOnly());

        courseFilterCombo.setItems(FXCollections.observableArrayList(ALL_COURSES_LABEL));
        courseFilterCombo.setValue(ALL_COURSES_LABEL);
        courseFilterCombo.setPrefWidth(130);
        courseFilterCombo.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (!updatingCourseFilter) {
                refreshTaskListOnly();
            }
        });

        sortCombo.setItems(FXCollections.observableArrayList(TaskSortOrder.values()));
        sortCombo.setValue(TaskSortOrder.DUE_DATE_ASC);
        sortCombo.valueProperty().addListener((obs, oldVal, newVal) -> refreshTaskListOnly());

        clearCompletedButton.getStyleClass().add("btn-secondary");
        clearCompletedButton.setOnAction(event -> handleClearCompleted());

        HBox toolbar = new HBox(8, searchField, filterCombo, courseFilterCombo, sortCombo, clearCompletedButton);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        return toolbar;
    }

    private void configureTaskListView() {
        taskListView.getStyleClass().add("task-list");
        emptyStateLabel.getStyleClass().add("empty-state");
        taskListView.setPlaceholder(emptyStateLabel);
        taskListView.setCellFactory(view -> new TaskListCell(this::handleCheckboxToggle));
        taskListView.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldSel, newSel) -> updateSelectionButtons());
        taskListView.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                Task selected = taskListView.getSelectionModel().getSelectedItem();
                if (selected != null) {
                    enterEditMode(selected);
                }
            }
        });
        taskListView.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.DELETE) {
                handleDeleteSelected();
            }
        });
    }

    private HBox buildActionBar(Stage stage) {
        toggleDoneButton.getStyleClass().add("btn-secondary");
        toggleDoneButton.setOnAction(event -> handleToggleSelected());

        editButton.getStyleClass().add("btn-secondary");
        editButton.setOnAction(event -> {
            Task selected = taskListView.getSelectionModel().getSelectedItem();
            if (selected != null) {
                enterEditMode(selected);
            }
        });

        deleteButton.getStyleClass().add("btn-danger");
        deleteButton.setOnAction(event -> handleDeleteSelected());

        openFileButton.getStyleClass().add("btn-secondary");
        openFileButton.setOnAction(event -> handleChooseStorageFile(stage));

        reloadButton.getStyleClass().add("btn-secondary");
        reloadButton.setOnAction(event -> handleReloadTasks());

        saveButton.getStyleClass().add("btn-primary");
        saveButton.setOnAction(event -> handleSaveTasks());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox bar = new HBox(8, toggleDoneButton, editButton, deleteButton, spacer, openFileButton, reloadButton, saveButton);
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

    private HBox buildStatusBar() {
        statusLabel.getStyleClass().addAll("status-label", StatusTone.INFO.styleClass);
        HBox bar = new HBox(statusLabel);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("status-bar");
        bar.setPadding(new Insets(8, 12, 8, 12));
        return bar;
    }

    private void handleSubmitTask() {
        String description = descriptionField.getText();
        String course = courseField.getText();
        LocalDate dueDate = dueDatePicker.getValue();
        com.example.studenttaskmanager.Priority priority = priorityCombo.getValue();
        try {
            if (editingTaskId == null) {
                service.addTask(description, course, dueDate, priority);
                clearComposerInputs();
                setStatus("Task added. Click Save to write changes to disk.", StatusTone.SUCCESS);
            } else {
                service.updateTask(editingTaskId, description, course, dueDate, priority);
                exitEditMode();
                setStatus("Task updated. Click Save to persist changes.", StatusTone.SUCCESS);
            }
            refreshView();
        } catch (IllegalArgumentException e) {
            setStatus(e.getMessage(), StatusTone.ERROR);
        }
    }

    private void handleCheckboxToggle(Task task, boolean completed) {
        service.setCompleted(task.getId(), completed);
        refreshView();
        setStatus(completed ? "Marked task as completed." : "Marked task as active.", StatusTone.INFO);
    }

    private void handleToggleSelected() {
        Task selected = taskListView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            setStatus("Select a task to toggle its status.", StatusTone.WARNING);
            return;
        }
        Task updated = service.toggleCompleted(selected.getId());
        refreshView();
        selectTaskById(updated.getId());
        setStatus(updated.isCompleted() ? "Task marked completed." : "Task marked active.", StatusTone.INFO);
    }

    private void handleDeleteSelected() {
        Task selected = taskListView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            setStatus("Select a task to delete.", StatusTone.WARNING);
            return;
        }
        if (selected.getId().equals(editingTaskId)) {
            exitEditMode();
        }
        service.deleteTask(selected.getId());
        refreshView();
        setStatus("Task deleted.", StatusTone.INFO);
    }

    private void handleClearCompleted() {
        int removed = service.clearCompleted();
        if (removed == 0) {
            setStatus("There are no completed tasks to clear.", StatusTone.INFO);
            return;
        }
        if (editingTaskId != null && service.findById(editingTaskId).isEmpty()) {
            exitEditMode();
        }
        refreshView();
        setStatus("Cleared " + removed + (removed == 1 ? " completed task." : " completed tasks."), StatusTone.SUCCESS);
    }

    private void handleSaveTasks() {
        try {
            service.save();
            refreshHeaderAndMeta();
            setStatus("Saved " + service.getAllTasks().size() + " task(s) to " + service.getStoragePath().getFileName() + ".",
                    StatusTone.SUCCESS);
        } catch (TaskStorageException e) {
            setStatus(e.getMessage(), StatusTone.ERROR);
        }
    }

    private void handleReloadTasks() {
        if (service.isDirty() && !confirmDiscardChanges("Reload from disk?")) {
            return;
        }
        exitEditMode();
        loadFromStorage(false);
        refreshView();
    }

    private void handleChooseStorageFile(Stage stage) {
        if (service.isDirty() && !confirmDiscardChanges("Switch task file?")) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select Task File");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Task Files (*.tsv, *.txt)", "*.tsv", "*.txt"),
                new FileChooser.ExtensionFilter("All Files", "*.*")
        );
        Path currentParent = service.getStoragePath().getParent();
        if (currentParent != null && currentParent.toFile().isDirectory()) {
            chooser.setInitialDirectory(currentParent.toFile());
        }
        File chosen = chooser.showOpenDialog(stage);
        if (chosen == null) {
            return;
        }
        exitEditMode();
        service.setStoragePath(chosen.toPath());
        loadFromStorage(false);
        refreshView();
    }

    private void loadInitialTasks() {
        loadFromStorage(true);
    }

    private void loadFromStorage(boolean startup) {
        try {
            TaskFileManager.LoadResult result = service.load();
            int count = result.tasks().size();
            if (result.migratedFromLegacy() && result.hasWarnings()) {
                setStatus(
                        "Loaded " + count + " legacy task(s) with " + result.warnings().size()
                                + " skipped line(s). Click Save to upgrade to V2 format.",
                        StatusTone.WARNING);
            } else if (result.migratedFromLegacy()) {
                setStatus(
                        "Loaded " + count + " legacy plain-text task(s). Click Save to upgrade to V2 format.",
                        StatusTone.WARNING);
            } else if (result.hasWarnings()) {
                setStatus(
                        "Loaded " + count + " task(s), skipped " + result.warnings().size()
                                + " malformed line(s).",
                        StatusTone.WARNING);
            } else {
                setStatus("Loaded " + count + " task(s) from " + service.getStoragePath().getFileName() + ".",
                        StatusTone.INFO);
            }
        } catch (TaskStorageException e) {
            if (e.isMissingFile() && startup) {
                setStatus("No saved task file yet. Add a task and click Save to create one.", StatusTone.INFO);
            } else if (e.isMissingFile()) {
                setStatus("Task file does not exist yet: " + service.getStoragePath().getFileName(), StatusTone.WARNING);
            } else {
                setStatus(e.getMessage(), StatusTone.ERROR);
            }
        }
    }

    private void enterEditMode(Task task) {
        editingTaskId = task.getId();
        descriptionField.setText(task.getDescription());
        courseField.setText(task.getCourse());
        dueDatePicker.setValue(task.getDueDate());
        priorityCombo.setValue(task.getPriority());
        submitButton.setText("Save Changes");
        cancelEditButton.setVisible(true);
        cancelEditButton.setManaged(true);
        descriptionField.requestFocus();
        descriptionField.positionCaret(descriptionField.getText().length());
        setStatus("Editing selected task. Press Enter or click Save Changes.", StatusTone.INFO);
    }

    private void exitEditMode() {
        editingTaskId = null;
        clearComposerInputs();
        submitButton.setText("Add Task");
        cancelEditButton.setVisible(false);
        cancelEditButton.setManaged(false);
    }

    private void clearComposerInputs() {
        descriptionField.clear();
        courseField.clear();
        dueDatePicker.setValue(null);
        priorityCombo.setValue(com.example.studenttaskmanager.Priority.MEDIUM);
    }

    private void refreshView() {
        refreshCourseFilterOptions();
        refreshHeaderAndMeta();
        refreshTaskListOnly();
    }

    private void refreshHeaderAndMeta() {
        Path path = service.getStoragePath();
        storagePathLabel.setText("Storage file: " + path.getFileName());
        storagePathLabel.setTooltip(new Tooltip(path.toString()));

        boolean dirty = service.isDirty();
        unsavedBadge.setVisible(dirty);
        unsavedBadge.setManaged(dirty);

        TaskManagerService.TaskStats stats = service.getStats(LocalDate.now());
        totalStatLabel.setText("Total: " + stats.total());
        activeStatLabel.setText("Active: " + stats.active());
        completedStatLabel.setText("Done: " + stats.completed());
        overdueStatLabel.setText("Overdue: " + stats.overdue());
        clearCompletedButton.setDisable(stats.completed() == 0);
    }

    private void refreshCourseFilterOptions() {
        updatingCourseFilter = true;
        try {
            String previous = courseFilterCombo.getValue();
            List<String> options = new ArrayList<>();
            options.add(ALL_COURSES_LABEL);
            options.addAll(service.getDistinctCourses());
            courseFilterCombo.setItems(FXCollections.observableArrayList(options));
            if (previous != null && options.contains(previous)) {
                courseFilterCombo.setValue(previous);
            } else {
                courseFilterCombo.setValue(ALL_COURSES_LABEL);
            }
        } finally {
            updatingCourseFilter = false;
        }
    }

    private void refreshTaskListOnly() {
        String selectedCourse = courseFilterCombo.getValue();
        String courseFilter = ALL_COURSES_LABEL.equals(selectedCourse) ? "" : selectedCourse;
        List<Task> visible = service.queryTasks(
                filterCombo.getValue(),
                searchField.getText(),
                courseFilter,
                sortCombo.getValue(),
                LocalDate.now()
        );
        taskListView.getItems().setAll(visible);
        if (service.getAllTasks().isEmpty()) {
            emptyStateLabel.setText("No tasks yet. Add your first assignment or study item above.");
        } else {
            emptyStateLabel.setText("No tasks match the current search or filter.");
        }
        updateSelectionButtons();
    }

    private void updateSelectionButtons() {
        boolean hasSelection = taskListView.getSelectionModel().getSelectedItem() != null;
        toggleDoneButton.setDisable(!hasSelection);
        editButton.setDisable(!hasSelection);
        deleteButton.setDisable(!hasSelection);
    }

    private void selectTaskById(UUID id) {
        for (int i = 0; i < taskListView.getItems().size(); i++) {
            if (taskListView.getItems().get(i).getId().equals(id)) {
                taskListView.getSelectionModel().select(i);
                return;
            }
        }
    }

    private void setStatus(String message, StatusTone tone) {
        statusLabel.setText(message);
        statusLabel.getStyleClass().removeAll(
                StatusTone.INFO.styleClass,
                StatusTone.SUCCESS.styleClass,
                StatusTone.WARNING.styleClass,
                StatusTone.ERROR.styleClass
        );
        statusLabel.getStyleClass().add(tone.styleClass);
    }

    private boolean confirmDiscardChanges(String header) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        if (primaryStage != null) {
            alert.initOwner(primaryStage);
        }
        alert.setTitle("Unsaved Changes");
        alert.setHeaderText(header);
        alert.setContentText("You have unsaved changes. Continuing will discard them.");
        Optional<ButtonType> choice = alert.showAndWait();
        return choice.isPresent() && choice.get() == ButtonType.OK;
    }

    private boolean confirmCloseIfUnsaved() {
        if (!service.isDirty()) {
            return true;
        }
        ButtonType saveAndExit = new ButtonType("Save & Exit", ButtonBar.ButtonData.YES);
        ButtonType exitWithoutSaving = new ButtonType("Exit Without Saving", ButtonBar.ButtonData.NO);
        ButtonType cancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION,
                "Save your task changes before closing?",
                saveAndExit, exitWithoutSaving, cancel);
        if (primaryStage != null) {
            alert.initOwner(primaryStage);
        }
        alert.setTitle("Unsaved Changes");
        alert.setHeaderText("You have unsaved changes.");

        Optional<ButtonType> choice = alert.showAndWait();
        if (choice.isEmpty() || choice.get() == cancel) {
            return false;
        }
        if (choice.get() == saveAndExit) {
            try {
                service.save();
                return true;
            } catch (TaskStorageException e) {
                setStatus(e.getMessage(), StatusTone.ERROR);
                return false;
            }
        }
        return true;
    }

    public static void main(String[] args) {
        launch(args);
    }
}
