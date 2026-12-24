package com.trackflow.dto;

import com.trackflow.entity.Product;

/** The short form of a product inside an order. */
public record ProductRef(Long id, String sku, String name, String unit) {

    public static ProductRef from(Product p) {
        return p == null ? null : new ProductRef(p.getId(), p.getSku(), p.getName(), p.getUnit());
    }
}
