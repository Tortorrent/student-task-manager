package com.example.studenttaskmanager;

import java.io.IOException;
import java.util.Objects;

/**
 * Typed checked exception for task persistence failures.
 */
public class TaskStorageException extends IOException {
    public enum ErrorType {
        FILE_NOT_FOUND,
        IO_ERROR
    }

    private final ErrorType errorType;

    public TaskStorageException(ErrorType errorType, String message) {
        super(message);
        this.errorType = Objects.requireNonNull(errorType, "ErrorType cannot be null.");
    }

    public TaskStorageException(ErrorType errorType, String message, Throwable cause) {
        super(message, cause);
        this.errorType = Objects.requireNonNull(errorType, "ErrorType cannot be null.");
    }

    public ErrorType getErrorType() {
        return errorType;
    }

    public boolean isMissingFile() {
        return errorType == ErrorType.FILE_NOT_FOUND;
    }
}
