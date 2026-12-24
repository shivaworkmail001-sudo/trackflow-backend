package com.trackflow.service;

import com.trackflow.dto.PaymentResponse;
import com.trackflow.dto.StartPaymentResponse;
import com.trackflow.dto.VerifyPaymentRequest;
import com.trackflow.entity.Order;
import com.trackflow.entity.Payment;
import com.trackflow.entity.PaymentStatus;
import com.trackflow.entity.User;
import com.trackflow.exception.ApiException;
import com.trackflow.payment.PaymentGateway;
import com.trackflow.repository.OrderRepository;
import com.trackflow.repository.PaymentRepository;
import com.trackflow.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional
public class PaymentService {

    private static final BigDecimal MINIMUM = new BigDecimal("1.00");

    private final PaymentGateway gateway;
    private final PaymentRepository payments;
    private final OrderRepository orders;
    private final UserRepository users;
    private final String currency;

    public PaymentService(PaymentGateway gateway, PaymentRepository payments, OrderRepository orders,
                          UserRepository users, @Value("${app.payments.currency:INR}") String currency) {
        this.gateway = gateway;
        this.payments = payments;
        this.orders = orders;
        this.users = users;
        this.currency = currency;
    }

    /** Step 1: the admin presses Pay. The amount always comes from the saved order, never from the browser. */
    public StartPaymentResponse start(Long orderId, Long adminId) {
        Order order = order(orderId);
        if (order.isPaid()) {
            throw ApiException.conflict("ALREADY_PAID", "This order is already paid");
        }
        BigDecimal amount = order.getTotalAmount();
        if (amount == null || amount.compareTo(MINIMUM) < 0) {
            throw ApiException.conflict("NO_PAYABLE_AMOUNT",
                    "Only orders with a product total of at least 1.00 can be paid here");
        }
        User admin = users.findById(adminId).orElseThrow(() -> ApiException.notFound("User"));
        long minor = amount.movePointRight(2).longValueExact();
        String providerOrderId = gateway.createOrder(order.getOrderNumber(), minor, currency);
        Payment payment = payments.save(new Payment(order, gateway.provider(), providerOrderId, amount, currency, admin));
        return new StartPaymentResponse(payment.getId(), gateway.provider(), gateway.keyId(), providerOrderId, minor,
                currency, order.getOrderNumber(), order.getCustomerName(), order.getCustomerPhone());
    }

    /** Step 2: the customer paid. The signature proves it came from the gateway and was not made up in the browser. */
    public PaymentResponse verify(Long orderId, VerifyPaymentRequest request) {
        Payment payment = payments.findByProviderOrderId(request.providerOrderId())
                .filter(p -> p.getOrder().getId().equals(orderId))
                .orElseThrow(() -> ApiException.notFound("Payment"));
        if (payment.getStatus() == PaymentStatus.PAID) {
            // The same proof sent twice (a double click, a retry) is fine and changes nothing.
            if (request.providerPaymentId().equals(payment.getProviderPaymentId())) {
                return PaymentResponse.from(payment);
            }
            throw ApiException.conflict("ALREADY_PAID", "This payment was already completed");
        }
        Order order = payment.getOrder();
        if (order.isPaid()) {
            throw ApiException.conflict("ALREADY_PAID", "This order is already paid");
        }
        if (!gateway.verify(request.providerOrderId(), request.providerPaymentId(), request.signature())) {
            throw new ApiException(org.springframework.http.HttpStatus.BAD_REQUEST, "PAYMENT_VERIFICATION_FAILED",
                    "The payment could not be verified, so the order was not marked as paid");
        }
        payment.markPaid(request.providerPaymentId());
        order.markPaid();
        return PaymentResponse.from(payment);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> list(Long orderId) {
        order(orderId);
        return payments.findByOrderIdOrderByIdDesc(orderId).stream().map(PaymentResponse::from).toList();
    }

    private Order order(Long id) {
        return orders.findById(id).orElseThrow(() -> ApiException.notFound("Order"));
    }
}
