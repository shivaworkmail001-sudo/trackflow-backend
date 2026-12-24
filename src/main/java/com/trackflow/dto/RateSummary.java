package com.trackflow.dto;

import com.trackflow.entity.RateSheet;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RateSummary(Long id, BigDecimal rate, LocalDate validFrom, LocalDate validTo) {

    public static RateSummary from(RateSheet r) {
        return r == null ? null : new RateSummary(r.getId(), r.getRate(), r.getValidFrom(), r.getValidTo());
    }
}
