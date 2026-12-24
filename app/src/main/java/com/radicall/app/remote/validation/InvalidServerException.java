package com.radicall.app.remote.validation;

import org.jetbrains.annotations.NotNull;

/**
 * Thrown when a server URL or response fails validation or compatibility checks.
 */
public class InvalidServerException extends RuntimeException {

    public InvalidServerException(@NotNull String message) {
        super(message);
    }

    public InvalidServerException(@NotNull String message, @NotNull Throwable cause) {
        super(message, cause);
    }
}
