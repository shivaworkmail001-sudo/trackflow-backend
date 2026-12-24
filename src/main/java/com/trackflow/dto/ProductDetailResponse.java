package com.trackflow.dto;

import java.util.List;

/** rateSheets are newest first. */
public record ProductDetailResponse(ProductResponse product, List<RateSheetResponse> rateSheets) {
}
