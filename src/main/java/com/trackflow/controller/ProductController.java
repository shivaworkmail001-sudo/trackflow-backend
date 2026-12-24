package com.trackflow.controller;

import com.trackflow.dto.*;
import com.trackflow.service.ProductImportService;
import com.trackflow.service.ProductService;
import com.trackflow.service.RateSheetService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

/** ADMIN only, enforced in SecurityConfig. */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;
    private final RateSheetService rateService;
    private final ProductImportService importService;

    public ProductController(ProductService productService, RateSheetService rateService,
                             ProductImportService importService) {
        this.productService = productService;
        this.rateService = rateService;
        this.importService = importService;
    }

    @GetMapping
    public PageResponse<ProductResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "name,asc") String sort) {
        return productService.search(q, active, page, size, sort);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductDetailResponse create(@Valid @RequestBody CreateProductRequest request, @AuthenticationPrincipal Jwt jwt) {
        return productService.create(request, CurrentUser.id(jwt));
    }

    @PostMapping("/import")
    public ImportResponse importProducts(@Valid @RequestBody ImportRequest request, @AuthenticationPrincipal Jwt jwt) {
        return importService.importProducts(request, CurrentUser.id(jwt));
    }

    @GetMapping("/{id}")
    public ProductDetailResponse get(@PathVariable Long id) {
        return productService.get(id);
    }

    @PatchMapping("/{id}")
    public ProductDetailResponse update(@PathVariable Long id, @Valid @RequestBody UpdateProductRequest request) {
        return productService.update(id, request);
    }

    @PostMapping("/{id}/rates")
    @ResponseStatus(HttpStatus.CREATED)
    public RateSheetResponse addRate(@PathVariable Long id, @Valid @RequestBody RateSheetRequest request,
                                     @AuthenticationPrincipal Jwt jwt) {
        return rateService.add(id, request, CurrentUser.id(jwt));
    }

    @PatchMapping("/{id}/rates/{rateId}")
    public RateSheetResponse updateRate(@PathVariable Long id, @PathVariable Long rateId,
                                        @Valid @RequestBody RateSheetRequest request) {
        return rateService.update(id, rateId, request);
    }
}
