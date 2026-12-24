package com.trackflow.service;

import com.trackflow.dto.RateSheetRequest;
import com.trackflow.dto.RateSheetResponse;
import com.trackflow.entity.Product;
import com.trackflow.entity.RateSheet;
import com.trackflow.entity.RateStatus;
import com.trackflow.entity.User;
import com.trackflow.exception.ApiException;
import com.trackflow.repository.ProductRepository;
import com.trackflow.repository.RateSheetRepository;
import com.trackflow.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class RateSheetService {

    private final RateSheetRepository rates;
    private final ProductRepository products;
    private final UserRepository users;
    private final Clock clock;

    public RateSheetService(RateSheetRepository rates, ProductRepository products, UserRepository users, Clock clock) {
        this.rates = rates;
        this.products = products;
        this.users = users;
        this.clock = clock;
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    public RateSheetResponse add(Long productId, RateSheetRequest request, Long userId) {
        Product product = lockedProduct(productId);
        RateSheet sheet = addTo(product, request.rate(), request.validFrom(), request.validTo(), userId);
        return RateSheetResponse.from(sheet, today());
    }

    /** For a product that is already locked or brand new. */
    RateSheet addTo(Product product, BigDecimal rate, LocalDate validFrom, LocalDate validTo, Long userId) {
        checkDates(validFrom, validTo, today());
        requireNoOverlap(product.getId(), validFrom, validTo, 0L);
        User user = users.findById(userId).orElseThrow(() -> ApiException.notFound("User"));
        return rates.save(new RateSheet(product, rate.setScale(2), validFrom, validTo, user));
    }

    public RateSheetResponse update(Long productId, Long rateId, RateSheetRequest request) {
        lockedProduct(productId);
        RateSheet sheet = rates.findById(rateId)
                .filter(r -> r.getProduct().getId().equals(productId))
                .orElseThrow(() -> ApiException.notFound("Rate sheet"));
        LocalDate today = today();
        RateStatus status = sheet.statusOn(today);
        if (status == RateStatus.EXPIRED) {
            throw ApiException.conflict("RATE_EXPIRED", "An expired rate sheet cannot be changed. Add a new one instead.");
        }
        if (status == RateStatus.ACTIVE && !sheet.getValidFrom().equals(request.validFrom())) {
            throw ApiException.conflict("RATE_STARTED", "The start date of a rate that is already in use cannot be changed.");
        }
        checkDates(request.validFrom(), request.validTo(), today);
        requireNoOverlap(productId, request.validFrom(), request.validTo(), sheet.getId());
        sheet.change(request.rate().setScale(2), request.validFrom(), request.validTo());
        return RateSheetResponse.from(sheet, today);
    }

    /** The rate that applies on a day, if any. */
    @Transactional(readOnly = true)
    public Optional<RateSheet> activeOn(Long productId, LocalDate day) {
        return rates.findActive(productId, day).stream().findFirst();
    }

    @Transactional(readOnly = true)
    public List<RateSheetResponse> forProduct(Long productId) {
        LocalDate today = today();
        return rates.findByProductIdOrderByValidFromDesc(productId).stream()
                .map(r -> RateSheetResponse.from(r, today)).toList();
    }

    static void checkDates(LocalDate validFrom, LocalDate validTo, LocalDate today) {
        if (validTo.isBefore(validFrom)) {
            throw ApiException.validation("validTo", "must be on or after the start date");
        }
        if (validTo.isBefore(today)) {
            throw ApiException.validation("validTo", "must not be in the past");
        }
    }

    private void requireNoOverlap(Long productId, LocalDate validFrom, LocalDate validTo, Long excludeId) {
        List<RateSheet> clash = rates.findOverlapping(productId, validFrom, validTo, excludeId);
        if (!clash.isEmpty()) {
            RateSheet other = clash.get(0);
            throw ApiException.conflict("RATE_OVERLAP", "These dates overlap the rate valid from "
                    + other.getValidFrom() + " to " + other.getValidTo() + ". Change the dates or end that rate first.");
        }
    }

    private Product lockedProduct(Long id) {
        return products.findByIdForUpdate(id).orElseThrow(() -> ApiException.notFound("Product"));
    }
}
