package com.lineupmaker.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class HealthCheckControllerTest {

    private HealthCheckController controller(String key) {
        HealthCheckController controller = new HealthCheckController();
        ReflectionTestUtils.setField(controller, "expectedHealthCheckKey", key);
        return controller;
    }

    @Test
    void acceptsOnlyTheExactKey() {
        HealthCheckController controller = controller("secret-key");

        assertThat(controller.externalHealthCheck("secret-key").getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(controller.externalHealthCheck("secret-kez").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(controller.externalHealthCheck("secret").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(controller.externalHealthCheck(null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
