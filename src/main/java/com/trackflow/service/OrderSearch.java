package com.trackflow.service;

import com.trackflow.entity.Order;
import com.trackflow.entity.OrderStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Search filters. Every field is optional; dates are UTC and both ends are included. */
public record OrderSearch(String q, OrderStatus status, Long driverId, LocalDate createdFrom, LocalDate createdTo) {

    Specification<Order> toSpecification() {
        return (order, query, cb) -> {
            List<Predicate> filters = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                // escape LIKE wildcards so they are searched as normal characters
                String text = "%" + q.trim().toLowerCase(Locale.ROOT)
                        .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
                filters.add(cb.or(
                        cb.like(cb.lower(order.get("orderNumber")), text, '!'),
                        cb.like(cb.lower(order.get("customerName")), text, '!'),
                        cb.like(cb.lower(order.get("customerPhone")), text, '!'),
                        cb.like(cb.lower(order.get("deliveryAddress")), text, '!')));
            }
            if (status != null) {
                filters.add(cb.equal(order.get("status"), status));
            }
            if (driverId != null) {
                filters.add(cb.equal(order.get("driver").get("id"), driverId));
            }
            if (createdFrom != null) {
                filters.add(cb.greaterThanOrEqualTo(order.get("createdAt"),
                        createdFrom.atStartOfDay().toInstant(ZoneOffset.UTC)));
            }
            if (createdTo != null) {
                filters.add(cb.lessThan(order.get("createdAt"),
                        createdTo.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC)));
            }
            return cb.and(filters.toArray(Predicate[]::new));
        };
    }
}
