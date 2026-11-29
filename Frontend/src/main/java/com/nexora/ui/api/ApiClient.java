package com.nexora.ui.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class ApiClient {
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build();
    private final String baseUrl;

    public ApiClient(String baseUrl) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    public JsonNode universities() throws Exception {
        return request("GET", "/universities", null, null);
    }

    public JsonNode register(String fullName, String email, String password,
                             long universityId, String registrationId) throws Exception {
        ObjectNode body = json.createObjectNode();
        body.put("fullName", fullName);
        body.put("email", email);
        body.put("password", password);
        body.put("universityId", universityId);
        body.put("registrationId", registrationId);
        body.put("timezone", "Asia/Karachi");
        return request("POST", "/auth/register", body, null);
    }

    public void verifyEmail(String verificationToken) throws Exception {
        ObjectNode body = json.createObjectNode();
        body.put("token", verificationToken);
        request("POST", "/auth/verify-email", body, null);
    }

    public void resendVerification(String email) throws Exception {
        ObjectNode body = json.createObjectNode();
        body.put("email", email);
        request("POST", "/auth/resend-verification", body, null);
    }

    public JsonNode login(String email, String password) throws Exception {
        ObjectNode body = json.createObjectNode();
        body.put("email", email);
        body.put("password", password);
        return request("POST", "/auth/login", body, null);
    }

    public JsonNode currentStudent(String jwt) throws Exception {
        return request("GET", "/students/me", null, jwt);
    }

    public JsonNode health() throws Exception {
        return request("GET", "/health", null, null);
    }

    public JsonNode academicGet(String path, String jwt) throws Exception {
        return request("GET", path, null, jwt);
    }

    public JsonNode academicWrite(String method, String path, ObjectNode body, String jwt) throws Exception {
        if (!method.equals("POST") && !method.equals("PUT") && !method.equals("DELETE")) {
            throw new IllegalArgumentException("Unsupported HTTP method");
        }
        return request(method, path, body, jwt);
    }

    public JsonNode moduleWrite(String method, String path, ObjectNode body, String jwt) throws Exception {
        if (!java.util.Set.of("POST", "PUT", "PATCH", "DELETE").contains(method))
            throw new IllegalArgumentException("Unsupported HTTP method");
        return request(method, path, body, jwt);
    }

    private JsonNode request(String method, String path, ObjectNode body, String jwt) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(12))
                .header("Accept", "application/json");
        if (jwt != null && !jwt.isBlank()) {
            builder.header("Authorization", "Bearer " + jwt);
        }
        if ("POST".equals(method) || "PUT".equals(method) || "PATCH".equals(method)) {
            builder.header("Content-Type", "application/json")
                    .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                            : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
        } else if ("DELETE".equals(method)) {
            builder.DELETE();
        } else {
            builder.GET();
        }
        HttpResponse<String> response;
        try {
            response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        } catch (ConnectException ex) {
            throw new IOException("Backend is offline. Start Spring Boot, then try again.");
        }
        JsonNode envelope;
        try {
            envelope = json.readTree(response.body());
        } catch (Exception ex) {
            throw new IOException("Unexpected response from backend (HTTP " + response.statusCode() + ").");
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300 ||
                !envelope.path("success").asBoolean(false)) {
            String message = envelope.path("message").asText("Request failed (HTTP " + response.statusCode() + ").");
            throw new IOException(message);
        }
        return envelope.path("data");
    }
}
