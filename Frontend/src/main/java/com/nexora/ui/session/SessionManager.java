package com.nexora.ui.session;

import com.fasterxml.jackson.databind.JsonNode;

public class SessionManager {
    private String accessToken;
    private JsonNode student;

    public void signIn(String accessToken, JsonNode student) {
        this.accessToken = accessToken;
        this.student = student;
    }

    public boolean isAuthenticated() {
        return accessToken != null && !accessToken.isBlank();
    }

    public String accessToken() {
        return accessToken;
    }

    public JsonNode student() {
        return student;
    }

    public void updateStudent(JsonNode student) {
        this.student = student;
    }

    public String studentName() {
        return student == null ? "Student" : student.path("fullName").asText("Student");
    }

    public void signOut() {
        accessToken = null;
        student = null;
    }
}
