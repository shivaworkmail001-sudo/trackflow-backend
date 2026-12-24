package com.trackflow.dto;

import com.trackflow.entity.OrderStatus;
import com.trackflow.entity.OrderStatusHistory;

import java.time.Instant;

public record HistoryResponse(OrderStatus fromStatus, OrderStatus toStatus, String changedBy, Instant changedAt) {

    public static HistoryResponse from(OrderStatusHistory h) {
        return new HistoryResponse(h.getFromStatus(), h.getToStatus(), h.getChangedBy().getUsername(),
                h.getChangedAt());
    }
}
