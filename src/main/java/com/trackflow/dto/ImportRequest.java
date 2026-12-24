package com.trackflow.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** With dryRun true the rows are only checked and nothing is saved. */
public record ImportRequest(@NotEmpty @Size(max = 1000) List<@NotNull ImportRow> rows, Boolean dryRun) {
}
