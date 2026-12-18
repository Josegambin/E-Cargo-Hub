package com.ecargohub.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IdempotencyServiceTest {

    @Mock
    private StringRedisTemplate redis;
    @Mock
    private ValueOperations<String, String> valueOperations;

    private IdempotencyService service;

    @BeforeEach
    void setUp() {
        service = new IdempotencyService(redis);
    }

    @Test
    void firstCommandIsMarkedAsProcessed() {
        UUID commandId = UUID.randomUUID();
        when(redis.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent("e-cargo-hub:processed-command:" + commandId, "1",
                Duration.ofHours(24))).thenReturn(true);

        assertTrue(service.tryMarkAsProcessed(commandId));
    }

    @Test
    void duplicateCommandIsDiscarded() {
        UUID commandId = UUID.randomUUID();
        when(redis.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent("e-cargo-hub:processed-command:" + commandId, "1",
                Duration.ofHours(24))).thenReturn(false);

        assertFalse(service.tryMarkAsProcessed(commandId));
    }

    @Test
    void nullCommandIdDoesNotBlockProcessing() {
        assertTrue(service.tryMarkAsProcessed(null));
    }

    @Test
    void clearDeletesTheCommandKey() {
        UUID commandId = UUID.randomUUID();

        service.clear(commandId);

        verify(redis).delete("e-cargo-hub:processed-command:" + commandId);
    }
}
