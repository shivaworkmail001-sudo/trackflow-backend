package com.trackflow.controller;

import com.trackflow.dto.*;
import com.trackflow.entity.OrderStatus;
import com.trackflow.service.OrderSearch;
import com.trackflow.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** ADMIN only, enforced in SecurityConfig. */
@RestController
@RequestMapping("/api")
public class AdminOrderController {

    private final OrderService orderService;

    public AdminOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(@Valid @RequestBody CreateOrderRequest request, @AuthenticationPrincipal Jwt jwt) {
        return orderService.create(request, CurrentUser.id(jwt));
    }

    @GetMapping("/orders")
    public PageResponse<OrderResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) Long driverId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort) {
        return orderService.search(new OrderSearch(q, status, driverId, createdFrom, createdTo), page, size, sort);
    }

    @GetMapping("/orders/counts")
    public Map<OrderStatus, Long> counts() {
        return orderService.countByStatus();
    }

    @GetMapping("/orders/{id}")
    public OrderDetailResponse get(@PathVariable Long id) {
        return orderService.get(id);
    }

    @PatchMapping("/orders/{id}/assignment")
    public OrderResponse assign(@PathVariable Long id, @Valid @RequestBody AssignDriverRequest request,
                                @AuthenticationPrincipal Jwt jwt) {
        return orderService.assignDriver(id, request.driverId(), CurrentUser.id(jwt));
    }

    @GetMapping("/drivers")
    public List<DriverResponse> drivers() {
        return orderService.drivers();
    }
}
