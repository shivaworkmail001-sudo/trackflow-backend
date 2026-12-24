package com.trackflow;

import com.trackflow.config.DemoDataSeeder;
import com.trackflow.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;

class DemoDataSeederTest extends IntegrationTest {

    @Autowired private ApplicationContext context;
    @Autowired private OrderService orderService;
    @Autowired private PasswordEncoder encoder;

    @Test
    void seederIsNotActiveOutsideTheLocalProfile() {
        assertEquals(0, context.getBeanNamesForType(DemoDataSeeder.class).length);
    }

    @Test
    void fillsAnEmptyDatabaseOnlyOnce() {
        history.deleteAllInBatch();
        orders.deleteAllInBatch();
        users.deleteAllInBatch();
        DemoDataSeeder seeder = new DemoDataSeeder(users, orderService, encoder, PASSWORD);

        seeder.run(null);
        seeder.run(null);

        assertEquals(3, users.count());
        assertEquals(6, orders.count());
    }
}
