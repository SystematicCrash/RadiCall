package com.radicall.app.domain.calls;

/**
 * Terminal outcome recorded when a call finishes for call history persistence.
 */
public enum CallOutcome {
    REJECTED,
    CANCELED,
    TIMEOUT,
    ENDED,
    PEER_DISCONNECTED,
    FAILED
}
