package com.trackflow.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/** rate, validFrom and validTo are optional, but give all three or none: they make the first rate sheet. */
public record CreateProductRequest(
        @NotBlank @Size(min = 2, max = 40) @Pattern(regexp = "[A-Za-z0-9._-]+", message = "may contain letters, digits, '.', '_' and '-' only")
        String sku,
        @NotBlank @Size(max = 150) String name,
        @Size(max = 500) String description,
        @Size(max = 20) String unit,
        @DecimalMin("0.00") @DecimalMax("9999999.99") @Digits(integer = 7, fraction = 2) BigDecimal rate,
        LocalDate validFrom,
        LocalDate validTo) {
}
