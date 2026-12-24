package com.ecargohub.backend.e2e;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

final class E2ECompose {

    static final String PROJECT_NAME = "ecargo-hub-e2e";
    static final String API_URL = "http://127.0.0.1:18081";
    static final String KEYCLOAK_URL = "http://127.0.0.1:18180";

    private static final Path COMPOSE_FILE = findComposeFile();
    private static final Duration START_TIMEOUT = Duration.ofMinutes(6);

    private E2ECompose() {
    }

    static void start() {
        run("docker", "compose", "-p", PROJECT_NAME, "-f", COMPOSE_FILE.toString(), "up", "-d", "--build");
    }

    static void stop() {
        try {
            run("docker", "compose", "-p", PROJECT_NAME, "-f", COMPOSE_FILE.toString(), "down", "--volumes",
                    "--remove-orphans");
        } catch (IllegalStateException error) {
            System.err.println("No se pudo detener el stack E2E: " + error.getMessage());
        }
    }

    static void waitForServices() {
        waitFor(API_URL + "/actuator/health");
        waitFor(KEYCLOAK_URL + "/realms/master/.well-known/openid-configuration");
    }

    private static void waitFor(String url) {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        long deadline = System.nanoTime() + START_TIMEOUT.toNanos();
        IOException lastError = null;

        while (System.nanoTime() < deadline) {
            try {
                HttpResponse<String> response = client.send(
                        HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(2)).GET().build(),
                        HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 200) {
                    return;
                }
            } catch (IOException error) {
                lastError = error;
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Espera E2E interrumpida", error);
            }

            try {
                Thread.sleep(1000);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Espera E2E interrumpida", error);
            }
        }

        throw new IllegalStateException("El servicio no respondió en " + START_TIMEOUT + ": " + url, lastError);
    }

    private static Path findComposeFile() {
        Path candidate = Path.of(System.getProperty("user.dir")).resolve("../../infrastructure/docker-compose.e2e.yml")
                .normalize();
        if (!Files.isRegularFile(candidate)) {
            throw new IllegalStateException("No se encontró docker-compose.e2e.yml: " + candidate);
        }
        return candidate;
    }

    private static void run(String... command) {
        List<String> args = new ArrayList<>(List.of(command));
        ProcessBuilder builder = new ProcessBuilder(args);
        builder.redirectErrorStream(true);

        try {
            Process process = builder.start();
            String output = new String(process.getInputStream().readAllBytes());
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new IllegalStateException("Comando fallido (" + exitCode + "): " + String.join(" ", args)
                        + "\n" + output);
            }
        } catch (IOException | InterruptedException error) {
            if (error instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new IllegalStateException("No se pudo ejecutar Docker Compose", error);
        }
    }
}
