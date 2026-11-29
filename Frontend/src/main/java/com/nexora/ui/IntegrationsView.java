package com.nexora.ui;

import com.fasterxml.jackson.databind.JsonNode;
import com.nexora.ui.api.ApiClient;
import com.nexora.ui.session.SessionManager;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

public class IntegrationsView extends VBox {
    public IntegrationsView(ApiClient api, SessionManager session) {
        super(12);
        setPadding(new Insets(12));
        Label title = new Label("University integrations");
        title.getStyleClass().add("card-heading");
        Label note = new Label("Nexora works with manual entry. Oracle CMS and e-learning live sync are not connected or authorized.");
        note.setWrapText(true);
        note.getStyleClass().add("subtle-text");
        Label output = new Label("Checking integration status...");
        output.setWrapText(true);
        output.getStyleClass().add("subtle-text");
        Button refresh = new Button("Refresh status");
        refresh.getStyleClass().add("outline-button");
        refresh.setOnAction(e -> load(api, session, output));
        getChildren().addAll(title, note, refresh, output);
        load(api, session, output);
    }

    private static void load(ApiClient api, SessionManager session, Label output) {
        output.setText("Loading integration status...");
        Thread worker = new Thread(() -> {
            try {
                JsonNode data = api.academicGet("/integrations", session.accessToken());
                StringBuilder details = new StringBuilder();
                if (!data.isArray() || data.isEmpty()) {
                    details.append("No university integration has been configured. Manual entry remains available.");
                } else {
                    for (JsonNode entry : data) {
                        String name = entry.path("integrationType").asText("Unknown").replace('_', ' ');
                        String status = entry.path("status").asText("PENDING_INVESTIGATION").replace('_', ' ');
                        details.append(name).append(" — ").append(status).append("\n");
                        String notes = entry.path("notes").asText("");
                        if (!notes.isBlank()) details.append(notes).append("\n");
                        details.append("\n");
                    }
                }
                Platform.runLater(() -> output.setText(details.toString().trim()));
            } catch (Exception ex) {
                Platform.runLater(() -> output.setText("Unable to load integration status: " + ex.getMessage()));
            }
        }, "nexora-integration-status");
        worker.setDaemon(true);
        worker.start();
    }
}
