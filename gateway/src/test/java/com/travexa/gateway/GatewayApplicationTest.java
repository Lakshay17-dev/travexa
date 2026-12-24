package com.travexa.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "server.port=0",
                "management.endpoints.web.exposure.include=health"
        }
)
class GatewayApplicationTest {

    @Test
    void applicationContextStarts() {
        // Successful context startup verifies gateway configuration and beans.
    }
}