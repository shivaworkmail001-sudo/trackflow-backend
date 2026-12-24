package com.trackflow.service;

import com.trackflow.dto.*;
import com.trackflow.entity.Product;
import com.trackflow.entity.RateSheet;
import com.trackflow.exception.ApiException;
import com.trackflow.repository.ProductRepository;
import com.trackflow.repository.RateSheetRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
public class ProductService {

    static final String DEFAULT_UNIT = "unit";

    private final ProductRepository products;
    private final RateSheetRepository rates;
    private final RateSheetService rateService;

    public ProductService(ProductRepository products, RateSheetRepository rates, RateSheetService rateService) {
        this.products = products;
        this.rates = rates;
        this.rateService = rateService;
    }

    public ProductDetailResponse create(CreateProductRequest request, Long userId) {
        String sku = normalizeSku(request.sku());
        boolean hasRate = request.rate() != null || request.validFrom() != null || request.validTo() != null;
        if (hasRate) {
            if (request.rate() == null) throw ApiException.validation("rate", "is required with the dates");
            if (request.validFrom() == null) throw ApiException.validation("validFrom", "is required with the rate");
            if (request.validTo() == null) throw ApiException.validation("validTo", "is required with the rate");
            RateSheetService.checkDates(request.validFrom(), request.validTo(), rateService.today());
        }
        if (products.existsBySku(sku)) {
            throw ApiException.conflict("DUPLICATE_SKU", "A product with SKU " + sku + " already exists");
        }
        Product product = products.save(new Product(sku, request.name().trim(), blankToNull(request.description()),
                unitOrDefault(request.unit())));
        if (hasRate) {
            rateService.addTo(product, request.rate(), request.validFrom(), request.validTo(), userId);
        }
        return detail(product);
    }

    public ProductDetailResponse update(Long id, UpdateProductRequest request) {
        Product product = products.findById(id).orElseThrow(() -> ApiException.notFound("Product"));
        if (request.name() != null && request.name().isBlank()) {
            throw ApiException.validation("name", "must not be blank");
        }
        product.update(
                request.name() != null ? request.name().trim() : product.getName(),
                request.description() != null ? blankToNull(request.description()) : product.getDescription(),
                request.unit() != null ? unitOrDefault(request.unit()) : product.getUnit(),
                request.active() != null ? request.active() : product.isActive());
        return detail(product);
    }

    @Transactional(readOnly = true)
    public ProductDetailResponse get(Long id) {
        return detail(products.findById(id).orElseThrow(() -> ApiException.notFound("Product")));
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> search(String q, Boolean active, int page, int size, String sort) {
        Page<Product> found = products.findAll(specification(q, active),
                Paging.of(page, size, sort, Paging.PRODUCT_SORT_FIELDS));
        Map<Long, List<RateSheet>> current = currentAndUpcoming(found.getContent());
        LocalDate today = rateService.today();
        return PageResponse.from(found, p -> summary(p, current.getOrDefault(p.getId(), List.of()), today));
    }

    private ProductDetailResponse detail(Product product) {
        Map<Long, List<RateSheet>> current = currentAndUpcoming(List.of(product));
        return new ProductDetailResponse(
                summary(product, current.getOrDefault(product.getId(), List.of()), rateService.today()),
                rateService.forProduct(product.getId()));
    }

    private Map<Long, List<RateSheet>> currentAndUpcoming(List<Product> list) {
        if (list.isEmpty()) return Map.of();
        List<Long> ids = list.stream().map(Product::getId).toList();
        return rates.findCurrentAndUpcoming(ids, rateService.today()).stream()
                .collect(Collectors.groupingBy(r -> r.getProduct().getId()));
    }

    /** The list is ordered by start date: the first rate that has started is current, the first that has not is next. */
    private static ProductResponse summary(Product product, List<RateSheet> notExpired, LocalDate today) {
        RateSheet current = notExpired.stream().filter(r -> !r.getValidFrom().isAfter(today)).findFirst().orElse(null);
        RateSheet next = notExpired.stream().filter(r -> r.getValidFrom().isAfter(today)).findFirst().orElse(null);
        return ProductResponse.from(product, current, next);
    }

    private static Specification<Product> specification(String q, Boolean active) {
        return (product, query, cb) -> {
            List<Predicate> filters = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                String text = "%" + q.trim().toLowerCase(Locale.ROOT)
                        .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
                filters.add(cb.or(
                        cb.like(cb.lower(product.get("sku")), text, '!'),
                        cb.like(cb.lower(product.get("name")), text, '!')));
            }
            if (active != null) {
                filters.add(cb.equal(product.get("active"), active));
            }
            return cb.and(filters.toArray(Predicate[]::new));
        };
    }

    static String normalizeSku(String sku) {
        return sku.trim().toUpperCase(Locale.ROOT);
    }

    static String unitOrDefault(String unit) {
        return unit == null || unit.isBlank() ? DEFAULT_UNIT : unit.trim();
    }

    static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
