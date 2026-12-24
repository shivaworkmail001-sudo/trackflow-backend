package com.trackflow.dto;

import java.time.Instant;
import java.util.List;

/** The one error format used by the whole API. */
public record ErrorResponse(Instant timestamp, int status, String code, String message, String path,
                            List<FieldError> fieldErrors) {

    public record FieldError(String field, String message) {
    }
}
