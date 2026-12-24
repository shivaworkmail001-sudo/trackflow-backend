package com.trackflow.dto;

import com.trackflow.entity.Product;
import com.trackflow.entity.RateSheet;

import java.time.Instant;

/** currentRate applies today; nextRate is the first rate that starts later. Either can be null. */
public record ProductResponse(Long id, String sku, String name, String description, String unit, boolean active,
                              RateSummary currentRate, RateSummary nextRate, Instant createdAt, Instant updatedAt) {

    public static ProductResponse from(Product p, RateSheet current, RateSheet next) {
        return new ProductResponse(p.getId(), p.getSku(), p.getName(), p.getDescription(), p.getUnit(), p.isActive(),
                RateSummary.from(current), RateSummary.from(next), p.getCreatedAt(), p.getUpdatedAt());
    }
}
