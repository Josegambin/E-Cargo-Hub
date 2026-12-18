package com.ecargohub.backend.websocket;

import com.ecargohub.backend.config.KeycloakJwtAuthenticationConverter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StompJwtAuthenticationInterceptorTest {

    @Mock
    private JwtDecoder jwtDecoder;
    @Mock
    private KeycloakJwtAuthenticationConverter authenticationConverter;
    @Mock
    private MessageChannel channel;

    private StompJwtAuthenticationInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new StompJwtAuthenticationInterceptor(jwtDecoder, authenticationConverter);
    }

    @Test
    void connectAuthenticatesBearerToken() {
        Jwt jwt = mock(Jwt.class);
        AbstractAuthenticationToken authentication = mock(AbstractAuthenticationToken.class);
        when(jwtDecoder.decode("token")).thenReturn(jwt);
        when(authenticationConverter.convert(jwt)).thenReturn(authentication);
        Message<?> message = stompMessage(StompCommand.CONNECT, "Authorization", "Bearer token");

        interceptor.preSend(message, channel);

        verify(authenticationConverter).convert(jwt);
        assertEquals(authentication, StompHeaderAccessor.getAccessor(message, StompHeaderAccessor.class).getUser());
    }

    @Test
    void connectRejectsMissingBearerToken() {
        Message<?> message = stompMessage(StompCommand.CONNECT, null, null);

        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> interceptor.preSend(message, channel));
    }

    @Test
    void connectRejectsNonBearerAuthorization() {
        Message<?> message = stompMessage(StompCommand.CONNECT, "Authorization", "Basic token");

        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> interceptor.preSend(message, channel));
    }

    @Test
    void subscribeAllowsViewerTopic() {
        Authentication authentication = authenticated("ROLE_VIEWER");
        Message<?> message = stompMessage(StompCommand.SUBSCRIBE, null, null);
        StompHeaderAccessor accessor = StompHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        accessor.setUser(authentication);
        accessor.setDestination("/topic/vehicles/1/position");

        interceptor.preSend(message, channel);
    }

    @Test
    void subscribeRejectsUnauthenticatedClient() {
        Message<?> message = stompMessage(StompCommand.SUBSCRIBE, null, null);

        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> interceptor.preSend(message, channel));
    }

    @Test
    void subscribeRejectsNonTopicDestination() {
        Authentication authentication = mock(Authentication.class);
        when(authentication.isAuthenticated()).thenReturn(true);
        Message<?> message = stompMessage(StompCommand.SUBSCRIBE, null, null);
        StompHeaderAccessor accessor = StompHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        accessor.setUser(authentication);
        accessor.setDestination("/app/command");

        assertThrows(AccessDeniedException.class, () -> interceptor.preSend(message, channel));
    }

    @Test
    void subscribeRejectsClientWithoutDashboardRole() {
        Authentication authentication = authenticated("ROLE_USER");
        Message<?> message = stompMessage(StompCommand.SUBSCRIBE, null, null);
        StompHeaderAccessor accessor = StompHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        accessor.setUser(authentication);
        accessor.setDestination("/topic/vehicles/1/position");

        assertThrows(AccessDeniedException.class, () -> interceptor.preSend(message, channel));
    }

    @Test
    void sendCommandIsNotSupported() {
        Message<?> message = stompMessage(StompCommand.SEND, null, null);

        assertThrows(AccessDeniedException.class, () -> interceptor.preSend(message, channel));
    }

    private Authentication authenticated(String role) {
        Authentication authentication = mock(Authentication.class);
        when(authentication.isAuthenticated()).thenReturn(true);
        doReturn(List.<GrantedAuthority>of(new SimpleGrantedAuthority(role)))
                .when(authentication).getAuthorities();
        return authentication;
    }

    private Message<?> stompMessage(StompCommand command, String headerName, String headerValue) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        if (headerName != null) {
            accessor.setNativeHeader(headerName, headerValue);
        }
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
