package com.ecargohub.backend.client;

import com.ecargohub.backend.dto.geo.GeoPointDto;
import com.ecargohub.backend.exception.ExternalServiceUnavailableException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriBuilder;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

class GraphHopperClientTests {

    @Test
    void parsesSuccessfulGraphHopperResponse() {
        GraphHopperClient client = clientWithApiKey();
        RestClient restClient = mock(RestClient.class);
        stubResponse(restClient, Map.of("paths", List.of(Map.of(
                "distance", 1000.0,
                "time", 5000L,
                "points", Map.of("coordinates", List.of(
                        List.of(40.0, -3.0),
                        List.of(41.0, -4.0)))))));
        ReflectionTestUtils.setField(client, "restClient", restClient);

        GraphHopperClient.GraphHopperRouteResult result = client.calculateRoute(new GeoPointDto(40.0, -3.0),
                new GeoPointDto(41.0, -4.0));

        assertEquals(1000.0, result.distanceMeters());
        assertEquals(5L, result.durationSeconds());
        assertEquals(2, result.geometry().coordinates().size());
    }

    @Test
    void rejectsNullMissingAndEmptyResponses() {
        GraphHopperClient client = clientWithApiKey();
        RestClient restClient = mock(RestClient.class);
        ReflectionTestUtils.setField(client, "restClient", restClient);

        stubResponse(restClient, null);
        assertThrows(IllegalStateException.class,
                () -> client.calculateRoute(new GeoPointDto(40.0, -3.0),
                        new GeoPointDto(41.0, -4.0)));

        stubResponse(restClient, Map.of());
        assertThrows(IllegalStateException.class,
                () -> client.calculateRoute(new GeoPointDto(40.0, -3.0),
                        new GeoPointDto(41.0, -4.0)));

        stubResponse(restClient, Map.of("paths", List.of()));
        assertThrows(IllegalStateException.class,
                () -> client.calculateRoute(new GeoPointDto(40.0, -3.0),
                        new GeoPointDto(41.0, -4.0)));
    }

    @Test
    void wrapsRestClientFailures() {
        GraphHopperClient client = clientWithApiKey();
        RestClient restClient = mock(RestClient.class);
        stubFailure(restClient);
        ReflectionTestUtils.setField(client, "restClient", restClient);

        assertThrows(ExternalServiceUnavailableException.class,
                () -> client.calculateRoute(new GeoPointDto(40.0, -3.0),
                        new GeoPointDto(41.0, -4.0)));
    }

    private GraphHopperClient clientWithApiKey() {
        GraphHopperClient client = new GraphHopperClient("https://graphhopper.test", "key");
        ReflectionTestUtils.setField(client, "apiKey", "key");
        return client;
    }

    @SuppressWarnings("unchecked")
    private void stubResponse(RestClient restClient, Map<String, Object> response) {
        RestClient.RequestHeadersUriSpec uriSpec = mock(RestClient.RequestHeadersUriSpec.class);
        RestClient.RequestHeadersSpec headersSpec = mock(RestClient.RequestHeadersSpec.class);
        RestClient.ResponseSpec responseSpec = mock(RestClient.ResponseSpec.class);
        UriBuilder uriBuilder = UriComponentsBuilder.newInstance();
        when(restClient.get()).thenReturn(uriSpec);
        doAnswer(invocation -> {
            Function<UriBuilder, URI> uriFunction = invocation.getArgument(0);
            uriFunction.apply(uriBuilder);
            return headersSpec;
        }).when(uriSpec).uri(any(Function.class));
        when(headersSpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.body(Map.class)).thenReturn(response);
    }

    @SuppressWarnings("unchecked")
    private void stubFailure(RestClient restClient) {
        RestClient.RequestHeadersUriSpec uriSpec = mock(RestClient.RequestHeadersUriSpec.class);
        RestClient.RequestHeadersSpec headersSpec = mock(RestClient.RequestHeadersSpec.class);
        RestClient.ResponseSpec responseSpec = mock(RestClient.ResponseSpec.class);
        UriBuilder uriBuilder = UriComponentsBuilder.newInstance();
        when(restClient.get()).thenReturn(uriSpec);
        doAnswer(invocation -> {
            Function<UriBuilder, URI> uriFunction = invocation.getArgument(0);
            uriFunction.apply(uriBuilder);
            return headersSpec;
        }).when(uriSpec).uri(any(Function.class));
        when(headersSpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.body(Map.class)).thenThrow(new RestClientException("down"));
    }
}
