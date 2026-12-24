package com.trackflow.dto;

import jakarta.validation.constraints.Size;

/** Send only what changes. A field that is missing (null) stays as it is. An empty description clears it. */
public record UpdateProductRequest(
        @Size(max = 150) String name,
        @Size(max = 500) String description,
        @Size(max = 20) String unit,
        Boolean active) {
}
