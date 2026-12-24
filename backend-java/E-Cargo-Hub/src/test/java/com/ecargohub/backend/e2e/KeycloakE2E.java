package com.ecargohub.backend.e2e;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class KeycloakE2E {

    static final String TEST_CLIENT = "ecargo-dashboard-e2e";
    static final String TEST_PASSWORD = "test-password";

    private static final String ADMIN_USERNAME = "admin";
    private static final String ADMIN_PASSWORD = "local-only-change-me";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private KeycloakE2E() {
    }

    static void createTestIdentity() {
        String adminToken = adminToken();
        createRealm(adminToken);
        createClient(adminToken);
        createUser(adminToken, "e2e-admin", "ADMIN");
        createUser(adminToken, "e2e-viewer", "VIEWER");
    }

    private static void createRealm(String adminToken) {
        Map<String, Object> realm = new LinkedHashMap<>();
        realm.put("realm", "e-cargo-hub");
        realm.put("enabled", true);
        realm.put("roles", Map.of("realm", List.of(
                Map.of("name", "ADMIN"),
                Map.of("name", "VIEWER"))));

        HttpResponse<String> response = request("POST", "/admin/realms", adminToken, json(realm),
                "application/json");
        expectStatus(response, 201);
    }

    static String token(String username) {
        HttpResponse<String> response = request("POST",
                "/realms/e-cargo-hub/protocol/openid-connect/token", null,
                form(Map.of("grant_type", "password", "client_id", TEST_CLIENT, "username", username, "password",
                        TEST_PASSWORD)),
                "application/x-www-form-urlencoded");
        expectStatus(response, 200);
        return parse(response).get("access_token").asString();
    }

    private static String adminToken() {
        HttpResponse<String> response = request("POST", "/realms/master/protocol/openid-connect/token", null,
                form(Map.of("grant_type", "password", "client_id", "admin-cli", "username", ADMIN_USERNAME,
                        "password", ADMIN_PASSWORD)),
                "application/x-www-form-urlencoded");
        expectStatus(response, 200);
        return parse(response).get("access_token").asString();
    }

    private static void createClient(String adminToken) {
        Map<String, Object> client = new LinkedHashMap<>();
        client.put("clientId", TEST_CLIENT);
        client.put("enabled", true);
        client.put("publicClient", true);
        client.put("standardFlowEnabled", false);
        client.put("directAccessGrantsEnabled", true);
        client.put("protocol", "openid-connect");

        HttpResponse<String> response = request("POST", "/admin/realms/e-cargo-hub/clients", adminToken,
                json(client), "application/json");
        expectStatus(response, 201);
    }

    private static void createUser(String adminToken, String username, String roleName) {
        Map<String, Object> user = new LinkedHashMap<>();
        user.put("username", username);
        user.put("enabled", true);
        user.put("emailVerified", true);
        user.put("firstName", "E2E");
        user.put("lastName", roleName);
        user.put("email", username + "@local.test");
        user.put("requiredActions", List.of());

        HttpResponse<String> response = request("POST", "/admin/realms/e-cargo-hub/users", adminToken,
                json(user), "application/json");
        expectStatus(response, 201);

        HttpResponse<String> usersResponse = request("GET",
                "/admin/realms/e-cargo-hub/users?username=" + URLEncoder.encode(username, StandardCharsets.UTF_8)
                        + "&exact=true",
                adminToken, null, null);
        expectStatus(usersResponse, 200);
        String userId = parse(usersResponse).get(0).get("id").asString();

        Map<String, Object> password = new LinkedHashMap<>();
        password.put("type", "password");
        password.put("value", TEST_PASSWORD);
        password.put("temporary", false);

        HttpResponse<String> passwordResponse = request("PUT",
                "/admin/realms/e-cargo-hub/users/" + userId + "/reset-password", adminToken, json(password),
                "application/json");
        expectStatus(passwordResponse, 204);

        HttpResponse<String> roleResponse = request("GET", "/admin/realms/e-cargo-hub/roles/" + roleName,
                adminToken, null, null);
        expectStatus(roleResponse, 200);
        JsonNode role = parse(roleResponse);

        HttpResponse<String> mappingResponse = request("POST",
                "/admin/realms/e-cargo-hub/users/" + userId + "/role-mappings/realm", adminToken,
                json(List.of(role)), "application/json");
        expectStatus(mappingResponse, 204);
    }

    private static HttpResponse<String> request(String method, String path, String token, String body,
            String contentType) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(E2ECompose.KEYCLOAK_URL + path))
                .timeout(Duration.ofSeconds(60));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (contentType != null) {
            builder.header("Content-Type", contentType);
        }
        HttpRequest.BodyPublisher publisher = body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body);
        builder.method(method, publisher);

        try {
            return HTTP.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Petición Keycloak interrumpida", error);
        } catch (Exception error) {
            throw new IllegalStateException("No se pudo llamar a Keycloak: " + path, error);
        }
    }

    private static void expectStatus(HttpResponse<String> response, int expected) {
        if (response.statusCode() != expected) {
            throw new IllegalStateException(
                    "Keycloak respondió HTTP " + response.statusCode() + ": " + response.body());
        }
    }

    private static JsonNode parse(HttpResponse<String> response) {
        try {
            return JSON.readValue(response.body(), JsonNode.class);
        } catch (Exception error) {
            throw new IllegalStateException("Respuesta Keycloak no válida", error);
        }
    }

    private static String json(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (Exception error) {
            throw new IllegalStateException("No se pudo serializar la petición Keycloak", error);
        }
    }

    private static String form(Map<String, String> values) {
        return values.entrySet().stream()
                .map(entry -> URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8))
                .reduce((left, right) -> left + "&" + right).orElse("");
    }
}
