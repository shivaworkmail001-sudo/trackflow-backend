package com.trackflow.controller;

import com.trackflow.dto.PaymentResponse;
import com.trackflow.dto.StartPaymentResponse;
import com.trackflow.dto.VerifyPaymentRequest;
import com.trackflow.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** ADMIN only: the path starts with /api/orders, which SecurityConfig limits to admins. */
@RestController
@RequestMapping("/api/orders/{orderId}/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StartPaymentResponse start(@PathVariable Long orderId, @AuthenticationPrincipal Jwt jwt) {
        return paymentService.start(orderId, CurrentUser.id(jwt));
    }

    @PostMapping("/verify")
    public PaymentResponse verify(@PathVariable Long orderId, @Valid @RequestBody VerifyPaymentRequest request) {
        return paymentService.verify(orderId, request);
    }

    @GetMapping
    public List<PaymentResponse> list(@PathVariable Long orderId) {
        return paymentService.list(orderId);
    }
}
