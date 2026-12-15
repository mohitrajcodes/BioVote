package com.biovote.common.response;

import java.time.Instant;
import java.util.Map;

public record ApiErrorResponse(
        boolean success,
        int status,
        String errorCode,
        String message,
        String path,
        Map<String, String> fieldErrors,
        Instant timestamp
) {
    public static ApiErrorResponse of(int status, String errorCode, String message, String path) {
        return new ApiErrorResponse(false, status, errorCode, message, path, Map.of(), Instant.now());
    }

    public static ApiErrorResponse of(int status, String errorCode, String message, String path, Map<String, String> fieldErrors) {
        return new ApiErrorResponse(false, status, errorCode, message, path, fieldErrors, Instant.now());
    }
}
