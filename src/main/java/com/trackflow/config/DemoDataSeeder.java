package com.trackflow.config;

import com.trackflow.dto.CreateOrderRequest;
import com.trackflow.entity.OrderStatus;
import com.trackflow.entity.Role;
import com.trackflow.entity.User;
import com.trackflow.repository.UserRepository;
import com.trackflow.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Demo users and orders. Only active in the "local" profile and only fills an empty database. */
@Component
@Profile("local")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final UserRepository users;
    private final OrderService orderService;
    private final PasswordEncoder passwordEncoder;
    private final String password;

    public DemoDataSeeder(UserRepository users, OrderService orderService, PasswordEncoder passwordEncoder,
                          @Value("${DEMO_PASSWORD:}") String password) {
        this.users = users;
        this.orderService = orderService;
        this.passwordEncoder = passwordEncoder;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        if (password.length() < 8 || password.length() > 72) {
            throw new IllegalStateException("Set DEMO_PASSWORD (8 to 72 characters) to create the demo users");
        }
        String hash = passwordEncoder.encode(password);
        User admin = users.save(new User("admin", hash, "Demo Admin", Role.ADMIN));
        User asha = users.save(new User("driver1", hash, "Asha Reddy", Role.DRIVER));
        User ravi = users.save(new User("driver2", hash, "Ravi Kumar", Role.DRIVER));

        order(admin, "Meena Sharma", "Books", null, OrderStatus.CREATED);
        order(admin, "John Mathew", "Laptop", null, OrderStatus.CREATED);
        order(admin, "Priya Nair", "Groceries", asha, OrderStatus.ASSIGNED);
        order(admin, "Imran Khan", "Documents", asha, OrderStatus.PICKED_UP);
        order(admin, "Sunita Rao", "Medicines", ravi, OrderStatus.ASSIGNED);
        order(admin, "David Paul", "Shoes", ravi, OrderStatus.DELIVERED);
        log.info("Demo data created: users admin, driver1, driver2 (password = DEMO_PASSWORD)");
    }

    /** Goes through the service, so each sample order also gets a correct history. */
    private void order(User admin, String customer, String item, User driver, OrderStatus target) {
        long id = orderService.create(new CreateOrderRequest(customer, "+91 90000 00000",
                "TrackFlow Warehouse, Hyderabad", "Sample address for " + customer, item, null, null), admin.getId()).id();
        if (driver == null) {
            return;
        }
        orderService.assignDriver(id, driver.getId(), admin.getId());
        for (OrderStatus next : OrderStatus.values()) {
            if (next.ordinal() > OrderStatus.ASSIGNED.ordinal() && next.ordinal() <= target.ordinal()) {
                orderService.updateStatus(id, next, driver.getId());
            }
        }
    }
}
