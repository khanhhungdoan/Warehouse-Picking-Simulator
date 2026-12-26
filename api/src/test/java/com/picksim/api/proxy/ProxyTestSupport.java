package com.picksim.api.proxy;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Starts the real web server on a random port. Proxy headers are handled by Tomcat itself,
 * so these tests need real HTTP requests, not the shortcut that MockMvc takes.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "picksim.users.admin-password=test-admin-password",
        "picksim.users.planner-password=test-planner-password"})
abstract class ProxyTestSupport {

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    static {
        POSTGRES.start(); // One database for all test classes here. Testcontainers removes it afterwards.
    }

    static final String RIGHT_PASSWORD = "test-admin-password";

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    /** Sends GET /api/warehouses as admin, as if a proxy had passed the given headers on. */
    HttpResponse<String> getWarehouses(String password, String... headers) throws IOException, InterruptedException {
        String login = Base64.getEncoder().encodeToString(("admin:" + password).getBytes(StandardCharsets.UTF_8));
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/warehouses"))
                .header("Authorization", "Basic " + login);
        if (headers.length > 0) {
            request.headers(headers);
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
