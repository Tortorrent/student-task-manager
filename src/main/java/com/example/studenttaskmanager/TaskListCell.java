package com.example.studenttaskmanager;

import javafx.geometry.Pos;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.function.BiConsumer;

/**
 * Custom JavaFX cell displaying a {@link Task} with a completion checkbox and metadata badges.
 */
public class TaskListCell extends ListCell<Task> {
    private static final DateTimeFormatter DUE_DATE_FORMAT = DateTimeFormatter.ofPattern("MMM d, yyyy");

    private final BiConsumer<Task, Boolean> onCompletionChanged;
    private final CheckBox completedCheckBox = new CheckBox();
    private final Label descriptionLabel = new Label();
    private final HBox metadataBox = new HBox(6);
    private final VBox textColumn = new VBox(4, descriptionLabel, metadataBox);
    private final HBox root = new HBox(10, completedCheckBox, textColumn);
    private boolean updating;

    public TaskListCell(BiConsumer<Task, Boolean> onCompletionChanged) {
        this.onCompletionChanged = Objects.requireNonNull(onCompletionChanged, "Callback cannot be null.");

        root.setAlignment(Pos.CENTER_LEFT);
        root.getStyleClass().add("task-cell-root");
        HBox.setHgrow(textColumn, Priority.ALWAYS);

        descriptionLabel.setWrapText(true);
        descriptionLabel.getStyleClass().add("task-description");
        metadataBox.setAlignment(Pos.CENTER_LEFT);

        completedCheckBox.setOnAction(event -> {
            if (!updating && getItem() != null) {
                this.onCompletionChanged.accept(getItem(), completedCheckBox.isSelected());
            }
        });
    }

    @Override
    protected void updateItem(Task task, boolean empty) {
        super.updateItem(task, empty);
        if (empty || task == null) {
            setText(null);
            setGraphic(null);
            return;
        }
        updating = true;
        try {
            completedCheckBox.setSelected(task.isCompleted());
            descriptionLabel.setText(task.getDescription());
            descriptionLabel.getStyleClass().remove("task-completed");
            if (task.isCompleted()) {
                descriptionLabel.getStyleClass().add("task-completed");
            }

            metadataBox.getChildren().clear();
            if (task.hasCourse()) {
                Label courseBadge = new Label(task.getCourse());
                courseBadge.getStyleClass().addAll("badge", "badge-course");
                metadataBox.getChildren().add(courseBadge);
            }

            Label priorityBadge = new Label(task.getPriority().getLabel());
            priorityBadge.getStyleClass().addAll("badge", priorityStyleClass(task.getPriority()));
            metadataBox.getChildren().add(priorityBadge);

            if (task.hasDueDate()) {
                LocalDate today = LocalDate.now();
                String prefix;
                String dueStyle;
                if (task.isOverdue(today)) {
                    prefix = "Overdue: ";
                    dueStyle = "badge-overdue";
                } else if (task.isDueToday(today)) {
                    prefix = "Due today: ";
                    dueStyle = "badge-due-today";
                } else {
                    prefix = "Due ";
                    dueStyle = "badge-due";
                }
                Label dueBadge = new Label(prefix + task.getDueDate().format(DUE_DATE_FORMAT));
                dueBadge.getStyleClass().addAll("badge", dueStyle);
                metadataBox.getChildren().add(dueBadge);
            }

            setText(null);
            setGraphic(root);
        } finally {
            updating = false;
        }
    }

    private static String priorityStyleClass(com.example.studenttaskmanager.Priority priority) {
        return switch (priority) {
            case HIGH -> "badge-priority-high";
            case MEDIUM -> "badge-priority-medium";
            case LOW -> "badge-priority-low";
        };
    }
}
