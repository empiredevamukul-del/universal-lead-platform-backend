package com.universalleads.common.api;

import java.time.Instant;
import java.util.List;

public record ApiErrorResponse(
        ErrorBody error
) {
    public static ApiErrorResponse of(String code, String message, String correlationId, List<FieldErrorResponse> fieldErrors) {
        return new ApiErrorResponse(new ErrorBody(code, message, fieldErrors, correlationId, Instant.now()));
    }

    public record ErrorBody(
            String code,
            String message,
            List<FieldErrorResponse> fieldErrors,
            String correlationId,
            Instant timestamp
    ) {
    }
}
