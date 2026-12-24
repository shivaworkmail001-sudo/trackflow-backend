package com.trackflow.dto;

import com.trackflow.entity.RateSheet;
import com.trackflow.entity.RateStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record RateSheetResponse(Long id, BigDecimal rate, LocalDate validFrom, LocalDate validTo, RateStatus status,
                                String createdBy, Instant createdAt) {

    public static RateSheetResponse from(RateSheet r, LocalDate today) {
        return new RateSheetResponse(r.getId(), r.getRate(), r.getValidFrom(), r.getValidTo(), r.statusOn(today),
                r.getCreatedBy().getUsername(), r.getCreatedAt());
    }
}
