package com.trackflow.dto;

import java.util.List;

public record OrderDetailResponse(OrderResponse order, List<HistoryResponse> history) {
}
