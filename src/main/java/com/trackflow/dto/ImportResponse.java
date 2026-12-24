package com.trackflow.dto;

import java.util.List;

/**
 * valid is true when every row passed. Nothing is saved unless valid is true and dryRun is false.
 * errors holds the first 100 problems; errorCount is the full number.
 */
public record ImportResponse(boolean dryRun, boolean valid, int rows, int productsCreated, int productsUpdated,
                             int ratesAdded, int errorCount, List<RowError> errors) {

    /** row counts the data rows from 1, not counting a header line. */
    public record RowError(int row, String field, String message) {
    }
}
