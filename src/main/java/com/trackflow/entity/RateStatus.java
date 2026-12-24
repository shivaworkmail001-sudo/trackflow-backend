package com.trackflow.entity;

import java.time.LocalDate;

public enum RateStatus {
    ACTIVE, UPCOMING, EXPIRED;

    public static RateStatus of(LocalDate validFrom, LocalDate validTo, LocalDate today) {
        if (validTo.isBefore(today)) return EXPIRED;
        if (validFrom.isAfter(today)) return UPCOMING;
        return ACTIVE;
    }
}
