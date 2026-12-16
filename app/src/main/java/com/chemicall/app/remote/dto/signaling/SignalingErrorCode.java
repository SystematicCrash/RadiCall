package com.chemicall.app.remote.dto.signaling;

/**
 * Error codes returned by signaling acknowledgement payloads.
 */
public enum SignalingErrorCode {
    INVALID_PAYLOAD,
    UNAUTHORIZED,
    DUPLICATE_USER,
    USER_OFFLINE,
    USER_BUSY,
    SELF_CALL,
    CALL_NOT_FOUND,
    INVALID_STATE,
    RATE_LIMITED
}
