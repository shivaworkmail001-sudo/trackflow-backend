package com.trackflow;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class ApplicationStartTest {

    /** Fails if the migration does not run or the entities do not match the tables. */
    @Test
    void applicationStarts() {
    }
}
