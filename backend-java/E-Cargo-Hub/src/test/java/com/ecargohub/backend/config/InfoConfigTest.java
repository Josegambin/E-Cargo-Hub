package com.ecargohub.backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.info.Info;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InfoConfigTest {

    @Test
    void contributesApplicationDetails() {
        Info.Builder builder = new Info.Builder();

        new InfoConfig().contribute(builder);

        Map<?, ?> app = (Map<?, ?>) builder.build().getDetails().get("app");
        assertEquals("E-Cargo Hub", app.get("name"));
        assertEquals("Backend de simulación logística", app.get("description"));
        assertTrue(app.get("startedAt") instanceof String);
    }
}
