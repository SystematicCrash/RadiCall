package com.radicall.app.remote.probe;

import org.jetbrains.annotations.NotNull;

/**
 * Thrown when a server URL or response fails validation or compatibility checks.
 */
public class ServerProbeException extends RuntimeException {

    public ServerProbeException(@NotNull String message) {
        super(message);
    }

    public ServerProbeException(@NotNull String message, @NotNull Throwable cause) {
        super(message, cause);
    }
}
