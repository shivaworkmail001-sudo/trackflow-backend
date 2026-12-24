package com.trackflow.dto;

/**
 * One line of the import. Everything is text, so that a bad value is reported against its own row
 * instead of failing the whole request. rate, validFrom (YYYY-MM-DD) and validTo are optional, but go together.
 */
public record ImportRow(String sku, String name, String description, String unit,
                        String rate, String validFrom, String validTo) {
}
