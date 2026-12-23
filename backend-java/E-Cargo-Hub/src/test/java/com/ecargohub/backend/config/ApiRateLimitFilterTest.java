package com.ecargohub.backend.config;

import com.ecargohub.backend.exception.ApiErrorResponseWriter;
import com.ecargohub.backend.service.ApiRateLimitService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.ObjectMapper;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApiRateLimitFilterTest {

    private final ApiRateLimitService rateLimitService = mock(ApiRateLimitService.class);
    private final ApiRateLimitFilter filter = new ApiRateLimitFilter(rateLimitService,
            new ApiErrorResponseWriter(new ObjectMapper()), 2, 60);

    @AfterEach
    void clearSecurityContext() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @Test
    void allowsRequestsWithinTheConfiguredLimit() throws Exception {
        when(rateLimitService.increment(anyString(), anyLong())).thenReturn(2L);
        AtomicBoolean chainCalled = new AtomicBoolean();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(apiRequest(), response, (request, result) -> chainCalled.set(true));

        assertTrue(chainCalled.get());
        assertEquals(200, response.getStatus());
    }

    @Test
    void rejectsRequestsAboveTheLimitWithRetryAfter() throws Exception {
        when(rateLimitService.increment(anyString(), anyLong())).thenReturn(3L);
        AtomicBoolean chainCalled = new AtomicBoolean();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(apiRequest(), response, (request, result) -> chainCalled.set(true));

        assertFalse(chainCalled.get());
        assertEquals(429, response.getStatus());
        assertTrue(Long.parseLong(response.getHeader("Retry-After")) > 0);
        assertTrue(response.getContentAsString().contains("\"error\":\"RATE_LIMITED\""));
    }

    @Test
    void returnsServiceUnavailableWhenRedisCannotApplyTheLimit() throws Exception {
        when(rateLimitService.increment(anyString(), anyLong()))
                .thenThrow(new DataAccessResourceFailureException("Redis unavailable"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(apiRequest(), response, (request, result) -> {
            throw new AssertionError("The request must not continue when the shared limiter is unavailable");
        });

        assertEquals(503, response.getStatus());
        assertTrue(response.getContentAsString().contains("\"error\":\"RATE_LIMITER_UNAVAILABLE\""));
    }

    @Test
    void doesNotLimitNonApiRequests() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/v3/api-docs");
        request.setServletPath("/v3/api-docs");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean();

        filter.doFilter(request, response, (servletRequest, servletResponse) -> chainCalled.set(true));

        assertTrue(chainCalled.get());
        verify(rateLimitService, org.mockito.Mockito.never()).increment(anyString(), anyLong());
    }

    @Test
    void rejectsInvalidConfigurationAndNullCounters() throws Exception {
        assertThrows(IllegalArgumentException.class,
                () -> new ApiRateLimitFilter(rateLimitService,
                        new ApiErrorResponseWriter(new ObjectMapper()), 0, 60));
        assertThrows(IllegalArgumentException.class,
                () -> new ApiRateLimitFilter(rateLimitService,
                        new ApiErrorResponseWriter(new ObjectMapper()), 2, 0));

        when(rateLimitService.increment(anyString(), anyLong())).thenReturn(null);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(apiRequest(), response, (request, result) -> {
            throw new AssertionError("The request must not continue without a counter");
        });
        assertEquals(503, response.getStatus());
    }

    @Test
    void identitiesUseAuthenticatedUsersAndFallbackAddresses() throws Exception {
        Authentication user = new UsernamePasswordAuthenticationToken("alice", "password",
                List.of(new SimpleGrantedAuthority("ROLE_USER")));
        SecurityContextHolder.getContext().setAuthentication(user);
        when(rateLimitService.increment(anyString(), anyLong())).thenReturn(1L);
        filter.doFilter(apiRequest(), new MockHttpServletResponse(), (request, response) -> {
        });

        Authentication anonymous = new AnonymousAuthenticationToken("key", "anonymous",
                List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")));
        SecurityContextHolder.getContext().setAuthentication(anonymous);
        filter.doFilter(apiRequest(), new MockHttpServletResponse(), (request, response) -> {
        });

        Authentication unauthenticated = mock(Authentication.class);
        when(unauthenticated.isAuthenticated()).thenReturn(false);
        SecurityContextHolder.getContext().setAuthentication(unauthenticated);
        filter.doFilter(apiRequest(), new MockHttpServletResponse(), (request, response) -> {
        });

        Authentication blankName = mock(Authentication.class);
        when(blankName.isAuthenticated()).thenReturn(true);
        when(blankName.getName()).thenReturn(" ");
        SecurityContextHolder.getContext().setAuthentication(blankName);
        MockHttpServletRequest unknownAddress = apiRequest();
        unknownAddress.setRemoteAddr(null);
        filter.doFilter(unknownAddress, new MockHttpServletResponse(), (request, response) -> {
        });

        SecurityContextHolder.clearContext();
        filter.doFilter(apiRequest(), new MockHttpServletResponse(), (request, response) -> {
        });
    }

    @Test
    void hashFailuresAreWrappedAsIllegalState() throws Exception {
        when(rateLimitService.increment(anyString(), anyLong())).thenReturn(1L);
        try (MockedStatic<MessageDigest> digest = Mockito.mockStatic(MessageDigest.class)) {
            when(MessageDigest.getInstance("SHA-256")).thenThrow(new NoSuchAlgorithmException());
            assertThrows(IllegalStateException.class,
                    () -> filter.doFilter(apiRequest(), new MockHttpServletResponse(),
                            (request, response) -> {
                            }));
        }
    }

    private MockHttpServletRequest apiRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/vehicles");
        request.setServletPath("/api/v1/vehicles");
        request.setRemoteAddr("127.0.0.1");
        return request;
    }
}
