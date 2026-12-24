package com.ecargohub.backend.e2e;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BackendE2E {

        private String adminToken;
        private String viewerToken;

        @BeforeAll
        void startStack() {
                E2ECompose.start();
                E2ECompose.waitForServices();
                RestAssured.baseURI = E2ECompose.API_URL;
                KeycloakE2E.createTestIdentity();
                adminToken = KeycloakE2E.token("e2e-admin");
                viewerToken = KeycloakE2E.token("e2e-viewer");
        }

        @AfterAll
        void stopStack() {
                E2ECompose.stop();
        }

        @Test
        void healthAndOpenApiAreAvailable() {
                given().when().get("/actuator/health")
                                .then().statusCode(200)
                                .body("status", equalTo("UP"));

                given().when().get("/v3/api-docs")
                                .then().statusCode(200)
                                .body("paths.'/api/v1/vehicles'", notNullValue());
        }

        @Test
        void viewerCanReadButCannotWrite() {
                given().auth().oauth2(viewerToken)
                                .when().get("/api/v1/vehicles")
                                .then().statusCode(200);

                given().auth().oauth2(viewerToken)
                                .contentType(ContentType.JSON)
                                .body(vehicleRequest("Viewer denied"))
                                .when().post("/api/v1/vehicles")
                                .then().statusCode(403);

                given().auth().oauth2(adminToken)
                                .when().get("/api/v1/vehicles")
                                .then().statusCode(200);
        }

        @Test
        void adminCanCreateReadUpdateAndDeleteVehicleAndRoute() {
                long vehicleId = createVehicle(adminToken, "E2E vehicle");

                given().auth().oauth2(adminToken)
                                .when().get("/api/v1/vehicles/{id}", vehicleId)
                                .then().statusCode(200)
                                .body("name", equalTo("E2E vehicle"));

                given().auth().oauth2(adminToken)
                                .contentType(ContentType.JSON)
                                .body(vehicleRequest("E2E vehicle updated"))
                                .when().put("/api/v1/vehicles/{id}", vehicleId)
                                .then().statusCode(200)
                                .body("name", equalTo("E2E vehicle updated"));

                long routeId = createRoute(adminToken, "E2E route");

                given().auth().oauth2(adminToken)
                                .when().get("/api/v1/routes/{routeId}", routeId)
                                .then().statusCode(200)
                                .body("name", equalTo("E2E route"));

                given().auth().oauth2(adminToken)
                                .when().delete("/api/v1/routes/{routeId}", routeId)
                                .then().statusCode(204);

                given().auth().oauth2(adminToken)
                                .when().delete("/api/v1/vehicles/{id}", vehicleId)
                                .then().statusCode(204);
        }

        @Test
        void invalidVehicleRequestReturnsBadRequest() {
                Map<String, Object> invalid = vehicleRequest("");

                given().auth().oauth2(adminToken)
                                .contentType(ContentType.JSON)
                                .body(invalid)
                                .when().post("/api/v1/vehicles")
                                .then().statusCode(400);
        }

        @Test
        void startPauseResumeAndStopFlowUsesKafkaAndPostgres() {
                long vehicleId = createVehicle(adminToken, "E2E simulation");
                long routeId = createRoute(adminToken, "E2E simulation route");

                given().auth().oauth2(adminToken)
                                .contentType(ContentType.JSON)
                                .body(Map.of("command", "START", "routeId", routeId))
                                .when().post("/api/v1/vehicles/{vehicleId}/commands", vehicleId)
                                .then().statusCode(200)
                                .body("command", equalTo("START"));

                waitForStatus(vehicleId, "EN_RUTA");

                given().auth().oauth2(adminToken)
                                .contentType(ContentType.JSON)
                                .body(Map.of("command", "PAUSE"))
                                .when().post("/api/v1/vehicles/{vehicleId}/commands", vehicleId)
                                .then().statusCode(200);

                waitForStatus(vehicleId, "PAUSADO");

                given().auth().oauth2(adminToken)
                                .contentType(ContentType.JSON)
                                .body(Map.of("command", "RESUME"))
                                .when().post("/api/v1/vehicles/{vehicleId}/commands", vehicleId)
                                .then().statusCode(200);

                waitForStatus(vehicleId, "EN_RUTA");

                given().auth().oauth2(adminToken)
                                .contentType(ContentType.JSON)
                                .body(Map.of("command", "STOP"))
                                .when().post("/api/v1/vehicles/{vehicleId}/commands", vehicleId)
                                .then().statusCode(200);

                waitForStatus(vehicleId, "STOPPED");

                given().auth().oauth2(adminToken)
                                .when().get("/api/v1/vehicles/{vehicleId}/telemetry", vehicleId)
                                .then().statusCode(200)
                                .body("size()", notNullValue());
        }

        @Test
        void devicePairingCreatesAReadOnlyDeviceToken() {
                long vehicleId = createVehicle(adminToken, "E2E device");

                String pairingCode = given().auth().oauth2(adminToken)
                                .when().post("/api/v1/vehicles/{vehicleId}/device-enrollments", vehicleId)
                                .then().statusCode(201)
                                .extract().path("pairingCode");

                String deviceToken = given()
                                .contentType(ContentType.JSON)
                                .body(Map.of("pairingCode", pairingCode, "deviceName", "E2E Android"))
                                .when().post("/api/v1/device-enrollments/claim")
                                .then().statusCode(201)
                                .extract().path("deviceToken");

                given().header("X-Vehicle-Device-Token", deviceToken)
                                .when().get("/api/v1/device/state")
                                .then().statusCode(200)
                                .body("vehicle.vehicleId", equalTo((int) vehicleId));
        }

        private static long createVehicle(String token, String name) {
                return given().auth().oauth2(token)
                                .contentType(ContentType.JSON)
                                .body(vehicleRequest(name))
                                .when().post("/api/v1/vehicles")
                                .then().statusCode(201)
                                .extract().jsonPath().getLong("id");
        }

        private static long createRoute(String token, String name) {
                Map<String, Object> route = new LinkedHashMap<>();
                route.put("name", name);
                route.put("origin", Map.of("latitude", 38.1408, "longitude", -0.8844));
                route.put("destination", Map.of("latitude", 37.9922, "longitude", -1.1307));

                return given().auth().oauth2(token)
                                .contentType(ContentType.JSON)
                                .body(route)
                                .when().post("/api/v1/routes")
                                .then().statusCode(201)
                                .extract().jsonPath().getLong("id");
        }

        private static Map<String, Object> vehicleRequest(String name) {
                Map<String, Object> request = new LinkedHashMap<>();
                request.put("name", name);
                request.put("type", "CAR");
                request.put("maxSpeed", 120.0);
                request.put("energyType", "BATTERY_ELECTRIC");
                request.put("energyCapacity", 75.0);
                request.put("energyConsumptionPer100", 18.0);
                return request;
        }

        private static void waitForStatus(long vehicleId, String expectedStatus) {
                Duration timeout = Duration.ofSeconds(60);
                long deadline = System.nanoTime() + timeout.toNanos();
                while (System.nanoTime() < deadline) {
                        Response response = given().auth().oauth2(adminTokenForStatus())
                                        .when().get("/api/v1/vehicles/{id}/status", vehicleId);
                        if (response.statusCode() == 200
                                        && expectedStatus.equals(response.jsonPath().getString("status"))) {
                                return;
                        }
                        try {
                                Thread.sleep(500);
                        } catch (InterruptedException error) {
                                Thread.currentThread().interrupt();
                                throw new IllegalStateException("Espera de estado E2E interrumpida", error);
                        }
                }
                throw new IllegalStateException("El vehículo " + vehicleId + " no alcanzó el estado " + expectedStatus);
        }

        private static String adminTokenForStatus() {
                return KeycloakE2E.token("e2e-admin");
        }
}
