package com.gridweaver.common;

import java.time.Instant;
import java.util.Map;

/**
 * Standardized error payload returned by GridWeaver REST endpoints.
 */
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> validationErrors
) {
}
