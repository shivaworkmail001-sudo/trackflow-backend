package com.trackflow.controller;

import com.trackflow.dto.*;
import com.trackflow.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

/** DRIVER only, enforced in SecurityConfig. The driver is always taken from the token. */
@RestController
@RequestMapping("/api/driver/orders")
public class DriverOrderController {

    private final OrderService orderService;

    public DriverOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public PageResponse<OrderResponse> list(@RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size,
                                            @AuthenticationPrincipal Jwt jwt) {
        return orderService.driverOrders(CurrentUser.id(jwt), page, size);
    }

    @GetMapping("/{id}")
    public OrderDetailResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return orderService.driverOrder(id, CurrentUser.id(jwt));
    }

    @PatchMapping("/{id}/status")
    public OrderResponse updateStatus(@PathVariable Long id, @Valid @RequestBody UpdateStatusRequest request,
                                      @AuthenticationPrincipal Jwt jwt) {
        return orderService.updateStatus(id, request.status(), CurrentUser.id(jwt));
    }
}
