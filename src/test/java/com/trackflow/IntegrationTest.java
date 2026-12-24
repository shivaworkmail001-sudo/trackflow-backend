package com.trackflow;

import com.trackflow.entity.Role;
import com.trackflow.entity.User;
import com.trackflow.repository.OrderRepository;
import com.trackflow.repository.OrderStatusHistoryRepository;
import com.trackflow.repository.ProductRepository;
import com.trackflow.repository.RateSheetRepository;
import com.trackflow.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Base class: real application, real MySQL test database, emptied before every test. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTest {

    protected static final String PASSWORD = "test-" + UUID.randomUUID();

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper mapper;
    @Autowired protected UserRepository users;
    @Autowired protected OrderRepository orders;
    @Autowired protected OrderStatusHistoryRepository history;
    @Autowired protected ProductRepository products;
    @Autowired protected com.trackflow.repository.PaymentRepository payments;
    @Autowired protected RateSheetRepository rateSheets;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private DataSource dataSource;

    protected User admin;
    protected User driver;
    protected User otherDriver;

    @BeforeEach
    void resetDatabase() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            if (!connection.getCatalog().endsWith("_test")) {
                throw new IllegalStateException("Refusing to delete data: TEST_DB_URL must end with _test");
            }
        }
        history.deleteAllInBatch();
        payments.deleteAllInBatch();
        orders.deleteAllInBatch();
        rateSheets.deleteAllInBatch();
        products.deleteAllInBatch();
        users.deleteAllInBatch();
        String hash = passwordEncoder.encode(PASSWORD);
        admin = users.save(new User("admin", hash, "Test Admin", Role.ADMIN));
        driver = users.save(new User("driver1", hash, "Asha Driver", Role.DRIVER));
        otherDriver = users.save(new User("driver2", hash, "Bala Driver", Role.DRIVER));
    }

    /** Logs in through the real API and returns the Authorization header value. */
    protected String bearer(User user) throws Exception {
        String body = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new Credentials(user.getUsername(), PASSWORD))))
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + mapper.readTree(body).get("token").asString();
    }

    /** Creates an order through the API as the admin and returns its id. */
    protected long createOrder(String customerName) throws Exception {
        String body = mvc.perform(post("/api/orders")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("customerName", customerName, "customerPhone", "+91 90000 00000",
                                "pickupAddress", "Warehouse 1", "deliveryAddress", "12 Lake Road",
                                "itemDescription", "Box"))))
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("id").asLong();
    }

    protected void assign(long orderId, User to) throws Exception {
        mvc.perform(patch("/api/orders/{id}/assignment", orderId)
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("driverId", to.getId()))))
                .andExpect(status().isOk());
    }

    protected String json(Object value) {
        return mapper.writeValueAsString(value);
    }

    private record Credentials(String username, String password) {
    }
}
