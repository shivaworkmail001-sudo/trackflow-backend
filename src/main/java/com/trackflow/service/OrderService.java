package com.trackflow.service;

import com.trackflow.dto.*;
import com.trackflow.entity.*;
import com.trackflow.exception.ApiException;
import com.trackflow.repository.OrderRepository;
import com.trackflow.repository.OrderStatusHistoryRepository;
import com.trackflow.repository.ProductRepository;
import com.trackflow.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@Transactional
public class OrderService {

    private final OrderRepository orders;
    private final OrderStatusHistoryRepository history;
    private final UserRepository users;

    private final ProductRepository products;
    private final RateSheetService rateService;

    public OrderService(OrderRepository orders, OrderStatusHistoryRepository history, UserRepository users,
                        ProductRepository products, RateSheetService rateService) {
        this.orders = orders;
        this.history = history;
        this.users = users;
        this.products = products;
        this.rateService = rateService;
    }

    public OrderResponse create(CreateOrderRequest request, Long adminId) {
        User admin = user(adminId);
        String notes = request.itemDescription() == null ? "" : request.itemDescription().trim();
        Product product = null;
        RateSheet rate = null;
        if (request.productId() == null) {
            if (request.quantity() != null) {
                throw ApiException.validation("productId", "is required when a quantity is given");
            }
            if (notes.isEmpty()) {
                throw ApiException.validation("itemDescription", "must not be blank");
            }
        } else {
            if (request.quantity() == null) {
                throw ApiException.validation("quantity", "is required with a product");
            }
            product = products.findById(request.productId())
                    .orElseThrow(() -> ApiException.validation("productId", "does not exist"));
            if (!product.isActive()) {
                throw ApiException.conflict("PRODUCT_INACTIVE", "Product " + product.getSku() + " is not active");
            }
            Product chosen = product;
            rate = rateService.activeOn(product.getId(), rateService.today())
                    .orElseThrow(() -> ApiException.conflict("NO_ACTIVE_RATE",
                            "Product " + chosen.getSku() + " has no rate valid today"));
            if (notes.isEmpty()) {
                notes = request.quantity() + " x " + product.getName();
                if (notes.length() > 255) notes = notes.substring(0, 255);
            }
        }
        String number = "TF-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase(Locale.ROOT);
        Order order = new Order(number, request.customerName().trim(), request.customerPhone().trim(),
                request.pickupAddress().trim(), request.deliveryAddress().trim(), notes, admin);
        if (product != null) {
            order.sell(product, rate, request.quantity());
        }
        order = orders.save(order);
        history.save(new OrderStatusHistory(order, null, OrderStatus.CREATED, admin));
        return OrderResponse.from(order);
    }

    public OrderResponse assignDriver(Long orderId, Long driverId, Long adminId) {
        Order order = orders.findById(orderId).orElseThrow(() -> ApiException.notFound("Order"));
        User driver = users.findById(driverId)
                .filter(u -> u.getRole() == Role.DRIVER)
                .orElseThrow(() -> ApiException.badRequest("driverId does not belong to a driver"));
        requireNextStatus(order, OrderStatus.ASSIGNED);
        order.assignTo(driver);
        history.save(new OrderStatusHistory(order, OrderStatus.CREATED, OrderStatus.ASSIGNED, user(adminId)));
        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> search(OrderSearch search, int page, int size, String sort) {
        return PageResponse.from(orders.findAll(search.toSpecification(), Paging.of(page, size, sort)),
                OrderResponse::from);
    }

    @Transactional(readOnly = true)
    public OrderDetailResponse get(Long orderId) {
        return detail(orders.findById(orderId).orElseThrow(() -> ApiException.notFound("Order")));
    }

    /** Every status is in the result, also those with no orders. */
    @Transactional(readOnly = true)
    public Map<OrderStatus, Long> countByStatus() {
        Map<OrderStatus, Long> counts = new LinkedHashMap<>();
        for (OrderStatus status : OrderStatus.values()) {
            counts.put(status, 0L);
        }
        orders.countByStatus().forEach(row -> counts.put(row.getStatus(), row.getTotal()));
        return counts;
    }

    @Transactional(readOnly = true)
    public List<DriverResponse> drivers() {
        return users.findByRoleOrderByFullName(Role.DRIVER).stream().map(DriverResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> driverOrders(Long driverId, int page, int size) {
        return PageResponse.from(orders.findByDriverId(driverId, Paging.of(page, size, "createdAt,desc")),
                OrderResponse::forDriver);
    }

    @Transactional(readOnly = true)
    public OrderDetailResponse driverOrder(Long orderId, Long driverId) {
        Order order = ownOrder(orderId, driverId);
        return new OrderDetailResponse(OrderResponse.forDriver(order), historyOf(order));
    }

    public OrderResponse updateStatus(Long orderId, OrderStatus next, Long driverId) {
        Order order = ownOrder(orderId, driverId);
        requireNextStatus(order, next);
        OrderStatus previous = order.getStatus();
        order.moveTo(next);
        history.save(new OrderStatusHistory(order, previous, next, user(driverId)));
        return OrderResponse.forDriver(order);
    }

    /** Another driver's order looks exactly like a missing one. */
    private Order ownOrder(Long orderId, Long driverId) {
        return orders.findByIdAndDriverId(orderId, driverId).orElseThrow(() -> ApiException.notFound("Order"));
    }

    private OrderDetailResponse detail(Order order) {
        return new OrderDetailResponse(OrderResponse.from(order), historyOf(order));
    }

    private List<HistoryResponse> historyOf(Order order) {
        return history.findByOrderIdOrderById(order.getId()).stream().map(HistoryResponse::from).toList();
    }

    private User user(Long id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("User"));
    }

    private static void requireNextStatus(Order order, OrderStatus next) {
        if (!order.getStatus().canMoveTo(next)) {
            throw ApiException.conflict("INVALID_STATUS_CHANGE",
                    "Cannot change status from " + order.getStatus() + " to " + next);
        }
    }
}
