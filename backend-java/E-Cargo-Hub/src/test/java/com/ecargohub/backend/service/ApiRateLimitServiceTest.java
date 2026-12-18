package com.ecargohub.backend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApiRateLimitServiceTest {

    @Mock
    private StringRedisTemplate redis;

    @SuppressWarnings("unchecked")
    @Test
    void incrementReturnsRedisCountAndUsesConfiguredTtl() {
        when(redis.execute(any(RedisScript.class), anyList(), anyString())).thenReturn(3L);

        ApiRateLimitService service = new ApiRateLimitService(redis);

        assertEquals(3L, service.increment("client:1", 60));
    }

    @SuppressWarnings("unchecked")
    @Test
    void incrementUsesTheProvidedKey() {
        when(redis.execute(any(RedisScript.class), anyList(), anyString())).thenReturn(1L);
        ApiRateLimitService service = new ApiRateLimitService(redis);

        service.increment("client:42", 60);

        org.mockito.Mockito.verify(redis).execute(any(RedisScript.class),
                org.mockito.ArgumentMatchers.eq(List.of("client:42")), org.mockito.ArgumentMatchers.eq("60"));
    }
}
