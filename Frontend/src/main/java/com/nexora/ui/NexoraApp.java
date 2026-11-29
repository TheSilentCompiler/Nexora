package com.nexora.ui;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.nexora.ui.api.ApiClient;
import com.nexora.ui.session.SessionManager;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

import javafx.application.Application;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class NexoraApp extends Application {

    private Stage window;
    private Scene scene;
    private final ApiClient api = new ApiClient(loadApiBaseUrl());
    private final SessionManager session = new SessionManager();

    private record UniversityChoice(long id, String code, String name) {
        @Override
        public String toString() {
            return name;
        }
    }

    @Override
    public void start(Stage stage) {
        window = stage;
        window.setTitle("Nexora | Academic & Personal Progress");
        scene = new Scene(buildLogin(""), 1120, 730);
        scene.getStylesheets().add(getClass().getResource("/css/nexora.css").toExternalForm());
        window.setScene(scene);
        window.setMinWidth(850);
        window.setMinHeight(600);
        window.show();
    }

    private String loadApiBaseUrl() {
        Properties settings = new Properties();
        try (InputStream in = getClass().getResourceAsStream("/config.properties")) {
            if (in != null) settings.load(in);
        } catch (IOException ex) {
            System.err.println("Could not load config.properties: " + ex.getMessage());
        }
        return settings.getProperty("nexora.api.baseUrl", "http://localhost:8080/api/v1");
    }

    private void navigate(Parent content) {
        scene.setRoot(content);
    }

    private Label text(String value, String styleClass) {
        Label label = new Label(value);
        label.getStyleClass().add(styleClass);
        label.setWrapText(true);
        return label;
    }

    private Button button(String caption, String styleClass) {
        Button result = new Button(caption);
        result.getStyleClass().add(styleClass);
        result.setMaxWidth(Double.MAX_VALUE);
        return result;
    }

    private <T> void runAsync(Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return work.call();
            }
        };
        task.setOnSucceeded(event -> onSuccess.accept(task.getValue()));
        task.setOnFailed(event -> onError.accept(task.getException()));
        Thread worker = new Thread(task, "nexora-api-request");
        worker.setDaemon(true);
        worker.start();
    }

    private String errorMessage(Throwable error) {
        String message = error.getMessage();
        return message == null || message.isBlank() ? "Request failed. Please try again." : message;
    }

    private Parent buildLogin(String savedEmail) {
        HBox screen = new HBox();
        screen.getStyleClass().add("login-page");

        VBox branding = new VBox(17);
        branding.getStyleClass().add("brand-panel");
        branding.setAlignment(Pos.CENTER_LEFT);
        branding.setPadding(new Insets(65));
        branding.getChildren().addAll(
                text("N  /  NEXORA", "brand-mark"),
                text("Your progress,\none place.", "brand-heading"),
                text("Academics, attendance, tasks, habits and more — designed for students who want clarity.", "brand-description"),
                text("JAVA FX  ·  SPRING BOOT  ·  MYSQL", "eyebrow")
        );
        HBox.setHgrow(branding, Priority.ALWAYS);

        StackPane right = new StackPane();
        right.getStyleClass().add("login-side");
        right.setPadding(new Insets(40));
        VBox form = new VBox(16);
        form.setMaxWidth(375);
        form.getChildren().addAll(
                text("Welcome to Nexora", "section-heading"),
                text("Sign in to your student account", "subtle-text")
        );
        TextField email = new TextField(savedEmail);
        email.setPromptText("you@example.com");
        PasswordField password = new PasswordField();
        password.setPromptText("Password");
        form.getChildren().addAll(text("Email", "field-label"), email,
                text("Password", "field-label"), password);

        Label feedback = text("", "notice-text");
        Button signIn = button("Sign in", "primary-button");
        signIn.setOnAction(event -> {
            String enteredEmail = email.getText().trim();
            String enteredPassword = password.getText();
            if (enteredEmail.isBlank() || enteredPassword.isBlank()) {
                feedback.setText("Enter your email and password.");
                return;
            }
            signIn.setDisable(true);
            feedback.setText("Signing in...");
            runAsync(() -> api.login(enteredEmail, enteredPassword), response -> {
                signIn.setDisable(false);
                String token = response.path("accessToken").asText("");
                JsonNode student = response.path("student");
                if (token.isBlank() || student.isMissingNode()) {
                    feedback.setText("Login response is missing student information.");
                    return;
                }
                session.signIn(token, student);
                password.clear();
                navigate(buildWorkspace("Dashboard"));
            }, error -> {
                signIn.setDisable(false);
                feedback.setText(errorMessage(error));
            });
        });
        password.setOnAction(event -> signIn.fire());

        Button register = button("Create an account", "outline-button");
        register.setOnAction(event -> navigate(buildRegister()));
        Button health = button("Check backend connection", "quiet-button");
        health.setOnAction(event -> {
            health.setDisable(true);
            feedback.setText("Checking backend connection...");
            runAsync(api::health, result -> {
                health.setDisable(false);
                feedback.setText("Backend reachable (HTTP 200).");
            }, error -> {
                health.setDisable(false);
                feedback.setText(errorMessage(error));
            });
        });
        form.getChildren().addAll(signIn, register, health, feedback);
        right.getChildren().add(form);
        right.setPrefWidth(510);
        screen.getChildren().addAll(branding, right);
        return screen;
    }

    private Parent buildRegister() {
        BorderPane outer = new BorderPane();
        outer.getStyleClass().add("plain-page");
        VBox form = new VBox(12);
        form.setMaxWidth(520);
        form.getChildren().addAll(
                text("Create your student account", "section-heading"),
                text("Your account is saved in Nexora's MySQL database.", "subtle-text"));

        TextField fullName = new TextField();
        fullName.setPromptText("Full name");
        TextField email = new TextField();
        email.setPromptText("Email address");
        ComboBox<UniversityChoice> university = new ComboBox<>();
        university.setPromptText("Loading universities...");
        university.setMaxWidth(Double.MAX_VALUE);
        TextField reg = new TextField();
        reg.setPromptText("University registration ID");
        PasswordField password = new PasswordField();
        password.setPromptText("At least 8 characters, a letter and a digit");
        PasswordField confirm = new PasswordField();
        confirm.setPromptText("Confirm password");
        Label feedback = text("Fetching universities from the backend...", "notice-text");
        Button submit = button("Create account", "primary-button");
        submit.setDisable(true);
        Button back = button("Back to login", "quiet-button");
        back.setOnAction(event -> navigate(buildLogin("")));

        form.getChildren().addAll(text("Full name", "field-label"), fullName,
                text("Email", "field-label"), email,
                text("University", "field-label"), university,
                text("Registration ID", "field-label"), reg,
                text("Password", "field-label"), password,
                text("Confirm password", "field-label"), confirm,
                submit, back, feedback);
        ScrollPane scroll = new ScrollPane(form);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("main-scroll");
        scroll.setPadding(new Insets(25));
        outer.setCenter(scroll);

        runAsync(api::universities, data -> {
            if (data.isArray()) {
                for (JsonNode item : data) {
                    university.getItems().add(new UniversityChoice(
                            item.path("id").asLong(),
                            item.path("code").asText(),
                            item.path("name").asText()));
                }
            }
            if (!university.getItems().isEmpty()) {
                university.getSelectionModel().selectFirst();
                university.setPromptText("Select university");
                submit.setDisable(false);
                feedback.setText("Choose your university, then complete the form.");
            } else {
                feedback.setText("No universities were returned by the backend.");
            }
        }, error -> feedback.setText(errorMessage(error)));

        submit.setOnAction(event -> {
            UniversityChoice choice = university.getValue();
            String name = fullName.getText().trim();
            String mail = email.getText().trim();
            String id = reg.getText().trim();
            String pass = password.getText();
            if (choice == null || name.isBlank() || mail.isBlank() || id.isBlank() || pass.isBlank()) {
                feedback.setText("Complete all fields and select a university.");
                return;
            }
            if (!pass.equals(confirm.getText())) {
                feedback.setText("The passwords do not match.");
                return;
            }
            submit.setDisable(true);
            feedback.setText("Creating your account...");
            runAsync(() -> api.register(name, mail, pass, choice.id(), id), result -> {
                password.clear();
                confirm.clear();
                navigate(buildVerification(mail));
            }, error -> {
                submit.setDisable(false);
                feedback.setText(errorMessage(error));
            });
        });
        return outer;
    }

    private Parent buildVerification(String email) {
        BorderPane outer = new BorderPane();
        outer.getStyleClass().add("plain-page");
        VBox form = new VBox(16);
        form.setMaxWidth(510);
        form.getChildren().addAll(
                text("Verify your email", "section-heading"),
                text("Registration saved for " + email, "subtle-text"),
                text("LOCAL TEST: Open the Spring Boot terminal and find the EMAIL_VERIFICATION token printed for this email. Paste it here. No verification email is sent in this development setup.", "notice-text"));
        TextField token = new TextField();
        token.setPromptText("Paste verification token");
        Label feedback = text("", "notice-text");
        Button verify = button("Verify account", "primary-button");
        verify.setOnAction(event -> {
            String value = token.getText().trim();
            if (value.isBlank()) {
                feedback.setText("Enter the verification token from the backend terminal.");
                return;
            }
            verify.setDisable(true);
            feedback.setText("Verifying account...");
            runAsync(() -> {
                api.verifyEmail(value);
                return true;
            }, result -> navigate(buildLogin(email)), error -> {
                verify.setDisable(false);
                feedback.setText(errorMessage(error));
            });
        });
        Button resend = button("Generate another verification token", "outline-button");
        resend.setOnAction(event -> {
            resend.setDisable(true);
            feedback.setText("Requesting a new token...");
            runAsync(() -> {
                api.resendVerification(email);
                return true;
            }, result -> {
                resend.setDisable(false);
                feedback.setText("Check the Spring Boot terminal for a NEW verification token.");
            }, error -> {
                resend.setDisable(false);
                feedback.setText(errorMessage(error));
            });
        });
        Button back = button("Back to sign in", "quiet-button");
        back.setOnAction(event -> navigate(buildLogin(email)));
        form.getChildren().addAll(text("Verification token", "field-label"), token, verify, resend, back, feedback);
        StackPane centered = new StackPane(form);
        centered.setPadding(new Insets(32));
        outer.setCenter(centered);
        return outer;
    }

    private Parent buildWorkspace(String selectedScreen) {
        if (!session.isAuthenticated()) return buildLogin("");

        BorderPane outer = new BorderPane();
        outer.getStyleClass().add("workspace");
        VBox sidebar = new VBox(5);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(228);
        sidebar.getChildren().addAll(text("N / NEXORA", "sidebar-logo"),
                text("SIGNED IN AS " + session.studentName(), "sidebar-caption"));
        String[] screens = {"Dashboard", "Academics", "Attendance", "Assignments", "Task Scheduler",
                "Quizzes", "Habits", "Fitness", "Calendar", "Notifications", "Analytics", "Integrations", "Profile"};
        for (String name : screens) {
            Button nav = button(name, "nav-button");
            if (name.equals(selectedScreen)) nav.getStyleClass().add("nav-active");
            nav.setOnAction(event -> navigate(buildWorkspace(name)));
            sidebar.getChildren().add(nav);
        }
        // Sign out is near the account name so it never falls below the visible sidebar.
        Button signOut = button("Sign out", "nav-button");
        signOut.getStyleClass().add("sign-out-button");
        signOut.setMaxWidth(Double.MAX_VALUE);
        signOut.setOnAction(event -> {
            session.signOut();
            navigate(buildLogin(""));
        });
        sidebar.getChildren().add(2, signOut);
        ScrollPane sidebarScroll = new ScrollPane(sidebar);
        sidebarScroll.setFitToWidth(true);
        sidebarScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        sidebarScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        sidebarScroll.setMinHeight(0);
        sidebarScroll.setPrefWidth(244);
        sidebarScroll.getStyleClass().add("sidebar-scroll");
        outer.setLeft(sidebarScroll);

        VBox body = new VBox(22);
        body.setPadding(new Insets(38, 44, 38, 44));
        String pageTitle = switch (selectedScreen) {
            case "Attendance" -> "Manual Attendance";
            case "Assignments" -> "Manual Assignments & Tasks";
            case "Quizzes" -> "Manual Quiz Tracking";
            default -> selectedScreen;
        };
        String pageDescription = switch (selectedScreen) {
            case "Profile" -> "Your account information from MySQL";
            case "Academics" -> "Your academic records";
            case "Attendance" -> "Record and review attendance yourself, course by course.";
            case "Assignments" -> "Create assignments and personal tasks manually; your scheduler stays updated.";
            case "Quizzes" -> "Schedule quizzes, record marks and review attempts manually.";
            case "Dashboard" -> "Your recorded academic and personal progress in one place.";
            default -> "Manage your saved Nexora records.";
        };
        VBox heading = new VBox(7, text(pageTitle, "section-heading"),
                text(pageDescription, "subtle-text"));
        body.getChildren().add(heading);

        if (selectedScreen.equals("Dashboard")) {
            body.getChildren().add(text("Welcome, " + session.studentName() + "!", "card-heading"));
            GridPane stats = new GridPane();
            stats.setHgap(15);
            stats.setVgap(15);
            VBox details = new VBox(12);
            details.getStyleClass().add("content-card");
            Label loading = text("Loading your saved progress...", "notice-text");
            body.getChildren().addAll(loading, stats, details);

            runAsync(() -> api.academicGet("/students/me/dashboard", session.accessToken()), data -> {
                loading.setText("Your latest progress from Nexora");
                JsonNode gpa = data.path("gpa");
                JsonNode attendance = data.path("attendance");
                stats.getChildren().clear();
                stats.add(statCard("CGPA", readable(gpa.path("cgpa")), "Saved course results"), 0, 0);
                stats.add(statCard("Attendance", percentage(attendance.path("overallPercent")), "Recorded class sessions"), 1, 0);
                stats.add(statCard("Open personal tasks", data.path("pendingTaskCount").asText("0"), "Not yet completed"), 0, 1);
                stats.add(statCard("Courses", data.path("courseCount").asText("0"), "Across your semesters"), 1, 1);

                details.getChildren().clear();
                JsonNode semester = data.path("currentSemester");
                details.getChildren().add(text("Current semester: " +
                        (semester.isObject() ? semester.path("name").asText("—") : "Not selected"), "card-heading"));
                JsonNode risk = attendance.path("atRiskCourses");
                int riskCount = risk.isArray() ? risk.size() : 0;
                details.getChildren().add(text("Attendance alerts: " + riskCount + " course(s) below target", "subtle-text"));
                JsonNode reminders = data.path("notifications");
                details.getChildren().add(text("Unread notifications: " + reminders.path("unreadCount").asInt(0), "subtle-text"));
                JsonNode upcoming = data.path("upcomingAssignments");
                details.getChildren().add(text("Priority assignments", "card-heading"));
                if (!upcoming.isArray() || upcoming.isEmpty()) {
                    details.getChildren().add(text("No open assignments yet.", "subtle-text"));
                } else {
                    for (JsonNode item : upcoming) {
                        details.getChildren().add(text("• " + item.path("title").asText("Untitled")
                                + "  |  " + item.path("importance").asText("MEDIUM")
                                + "  |  " + readable(item.path("dueAt")), "subtle-text"));
                    }
                }
                JsonNode quizzes = data.path("upcomingQuizzes");
                details.getChildren().add(text("Upcoming quizzes", "card-heading"));
                if (!quizzes.isArray() || quizzes.isEmpty()) {
                    details.getChildren().add(text("No upcoming quizzes.", "subtle-text"));
                } else {
                    for (JsonNode quiz : quizzes) {
                        details.getChildren().add(text("• " + quiz.path("title").asText("Quiz")
                                + "  |  " + readable(quiz.path("scheduledAt")), "subtle-text"));
                    }
                }
            }, error -> loading.setText(errorMessage(error)));
        } else if (selectedScreen.equals("Academics")) {
            body.getChildren().add(new AcademicsView(api, session));
        } else if (java.util.Set.of("Attendance", "Assignments", "Task Scheduler", "Quizzes",
                "Habits", "Fitness", "Calendar", "Notifications", "Analytics", "DSA Showcase").contains(selectedScreen)) {
            body.getChildren().add(new ModulesView(selectedScreen, api, session));
        } else if (selectedScreen.equals("Integrations")) {
            body.getChildren().add(new IntegrationsView(api, session));
        } else if (selectedScreen.equals("Profile")) {
            VBox profile = new VBox(12,
                    text("Full name: " + session.student().path("fullName").asText("—"), "field-label"),
                    text("Email: " + session.student().path("email").asText("—"), "subtle-text"),
                    text("University: " + session.student().path("universityName").asText("—"), "subtle-text"),
                    text("Registration ID: " + session.student().path("registrationId").asText("—"), "subtle-text"),
                    text("Email verified: " + session.student().path("emailVerified").asBoolean(false), "subtle-text"));
            Label feedback = text("", "notice-text");
            Button refresh = button("Refresh profile from backend", "outline-button");
            refresh.setOnAction(event -> {
                refresh.setDisable(true);
                feedback.setText("Refreshing profile...");
                runAsync(() -> api.currentStudent(session.accessToken()), student -> {
                    session.updateStudent(student);
                    navigate(buildWorkspace("Profile"));
                }, error -> {
                    refresh.setDisable(false);
                    feedback.setText(errorMessage(error));
                });
            });
            Button editProfile = button("Edit profile", "primary-button");
            editProfile.setOnAction(event -> showProfileEditor());
            Button changePassword = button("Change password", "outline-button");
            changePassword.setOnAction(event -> showChangePassword());
            profile.getChildren().addAll(editProfile, changePassword, refresh, feedback);
            profile.getStyleClass().add("content-card");
            body.getChildren().add(profile);
        } else {
            VBox placeholder = new VBox(12);
            placeholder.getStyleClass().add("content-card");
            placeholder.getChildren().addAll(text(selectedScreen + " module", "card-heading"),
                    text(moduleDescription(selectedScreen), "subtle-text"),
                    text("Not connected to a data API yet. No sample values are shown as real records.", "notice-text"));
            body.getChildren().add(placeholder);
        }
        ScrollPane scroller = new ScrollPane(body);
        scroller.setFitToWidth(true);
        scroller.getStyleClass().add("main-scroll");
        outer.setCenter(scroller);
        return outer;
    }


    private String readable(JsonNode node) {
        return node == null || node.isNull() || node.isMissingNode() || node.asText().isBlank()
                ? "—" : node.asText();
    }

    private String percentage(JsonNode node) {
        String value = readable(node);
        return value.equals("—") ? value : value + "%";
    }

    private void showProfileEditor() {
        JsonNode student = session.student();
        TextField fullName = new TextField(student.path("fullName").asText(""));
        TextField registrationId = new TextField(student.path("registrationId").asText(""));
        TextField timezone = new TextField(student.path("timezone").asText("Asia/Karachi"));
        TextField targetCgpa = new TextField(readable(student.path("targetCgpa")).replace("—", ""));
        javafx.scene.control.CheckBox emails = new javafx.scene.control.CheckBox("Enable email notifications when mail is configured");
        emails.setSelected(student.path("emailNotificationsEnabled").asBoolean(false));

        VBox form = new VBox(9,
                text("Full name", "field-label"), fullName,
                text("Registration ID", "field-label"), registrationId,
                text("Timezone (IANA format)", "field-label"), timezone,
                text("Target CGPA (optional)", "field-label"), targetCgpa, emails);
        form.setPadding(new Insets(12));
        javafx.scene.control.Dialog<javafx.scene.control.ButtonType> dialog = new javafx.scene.control.Dialog<>();
        dialog.setTitle("Edit Nexora profile");
        dialog.setHeaderText("Update student information");
        dialog.getDialogPane().setContent(form);
        dialog.getDialogPane().getButtonTypes().addAll(
                javafx.scene.control.ButtonType.OK, javafx.scene.control.ButtonType.CANCEL);
        if (dialog.showAndWait().orElse(javafx.scene.control.ButtonType.CANCEL)
                != javafx.scene.control.ButtonType.OK) return;

        ObjectNode payload = new ObjectMapper().createObjectNode();
        payload.put("fullName", fullName.getText().trim());
        payload.put("registrationId", registrationId.getText().trim());
        payload.put("timezone", timezone.getText().trim());
        if (!targetCgpa.getText().isBlank()) {
            try {
                payload.put("targetCgpa", new java.math.BigDecimal(targetCgpa.getText().trim()));
            } catch (NumberFormatException ex) {
                new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR,
                        "Target CGPA must be a number, such as 3.50").showAndWait();
                return;
            }
        }
        payload.put("emailNotificationsEnabled", emails.isSelected());
        runAsync(() -> api.moduleWrite("PUT", "/students/me", payload, session.accessToken()), result -> {
            session.updateStudent(result);
            navigate(buildWorkspace("Profile"));
        }, error -> new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR,
                errorMessage(error)).showAndWait());
    }

    private void showChangePassword() {
        PasswordField currentPassword = new PasswordField();
        currentPassword.setPromptText("Current password");
        PasswordField newPassword = new PasswordField();
        newPassword.setPromptText("New password");
        PasswordField confirm = new PasswordField();
        confirm.setPromptText("Repeat new password");
        VBox form = new VBox(9,
                text("Current password", "field-label"), currentPassword,
                text("New password", "field-label"), newPassword,
                text("Confirm new password", "field-label"), confirm);
        form.setPadding(new Insets(12));
        javafx.scene.control.Dialog<javafx.scene.control.ButtonType> dialog = new javafx.scene.control.Dialog<>();
        dialog.setTitle("Change password");
        dialog.setHeaderText("Secure your Nexora account");
        dialog.getDialogPane().setContent(form);
        dialog.getDialogPane().getButtonTypes().addAll(
                javafx.scene.control.ButtonType.OK, javafx.scene.control.ButtonType.CANCEL);
        if (dialog.showAndWait().orElse(javafx.scene.control.ButtonType.CANCEL)
                != javafx.scene.control.ButtonType.OK) return;
        if (currentPassword.getText().isBlank() || newPassword.getText().isBlank()
                || !newPassword.getText().equals(confirm.getText())) {
            new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR,
                    "Enter both passwords and make sure the new passwords match.").showAndWait();
            return;
        }
        ObjectNode payload = new ObjectMapper().createObjectNode();
        payload.put("currentPassword", currentPassword.getText());
        payload.put("newPassword", newPassword.getText());
        currentPassword.clear();
        newPassword.clear();
        confirm.clear();
        runAsync(() -> api.moduleWrite("POST", "/auth/change-password", payload, session.accessToken()),
                ignored -> new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION,
                        "Your password has been updated.").showAndWait(),
                error -> new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR,
                        errorMessage(error)).showAndWait());
    }

    private VBox statCard(String name, String value, String detail) {
        VBox item = new VBox(10, text(name, "subtle-text"), text(value, "stat-value"), text(detail, "hint-text"));
        item.getStyleClass().add("stat-card");
        item.setMinWidth(235);
        return item;
    }

    private String moduleDescription(String name) {
        return switch (name) {
            case "Academics" -> "Your semesters, courses, marks, and GPA/CGPA will live here.";
            case "Attendance" -> "Manual attendance sessions, course percentages, and remaining absences.";
            case "Assignments" -> "Create assignments, manage deadlines, and track completion.";
            case "Task Scheduler" -> "Your custom MinHeap will prioritize assignments and personal tasks. Quizzes remain separate.";
            case "Quizzes" -> "Track upcoming quizzes, attempts, marks, and performance.";
            case "Habits" -> "Build daily habits and track streaks over time.";
            case "Calendar" -> "A combined view of assignments, personal tasks, and quizzes.";
            case "Notifications" -> "In-app reminders about your upcoming work.";
            case "DSA Showcase" -> "Explore the real scheduler heap and interactive data-structure demonstrations.";
            default -> "Nexora student module.";
        };
    }
}
