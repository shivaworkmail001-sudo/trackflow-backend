package com.trackflow.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Both dates are included: a rate valid 1 Jan to 31 Jan applies on both days. */
public record RateSheetRequest(
        @NotNull @DecimalMin("0.00") @DecimalMax("9999999.99") @Digits(integer = 7, fraction = 2) BigDecimal rate,
        @NotNull LocalDate validFrom,
        @NotNull LocalDate validTo) {
}
