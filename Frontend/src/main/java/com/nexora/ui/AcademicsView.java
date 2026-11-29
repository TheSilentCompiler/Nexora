package com.nexora.ui;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.nexora.ui.api.ApiClient;
import com.nexora.ui.session.SessionManager;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

public class AcademicsView extends VBox {
    private final ApiClient api;
    private final SessionManager session;
    private final ObjectMapper json = new ObjectMapper();
    private final ComboBox<Choice> semesterSelect = new ComboBox<>();
    private final VBox courseList = new VBox(10);
    private final TextField courseSearch = new TextField();
    private final Label status = new Label();
    private final Label semesterGpa = new Label("Semester GPA: —");
    private final Label cgpa = new Label("CGPA: —");
    private long selectedSemesterId = -1;
    private int courseViewRequestId = 0;

    private record Choice(long id, String label, JsonNode data) {
        @Override public String toString() { return label; }
    }

    public AcademicsView(ApiClient api, SessionManager session) {
        this.api = api;
        this.session = session;
        setSpacing(18);
        setPadding(new Insets(0, 0, 30, 0));
        Label intro = new Label("Manage your semesters and courses. All changes are saved to MySQL.");
        intro.getStyleClass().add("subtle-text");
        Button addSemester = action("+ New semester");
        addSemester.setOnAction(e -> showSemesterForm(null));
        HBox top = new HBox(14, intro, addSemester);
        top.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(intro, Priority.ALWAYS);
        getChildren().add(top);

        semesterSelect.setPromptText("Select a semester");
        semesterSelect.setPrefWidth(260);
        semesterSelect.setOnAction(e -> {
            Choice choice = semesterSelect.getValue();
            selectedSemesterId = choice == null ? -1 : choice.id();
            courseSearch.clear();
            loadCourses();
        });
        Button editSemester = action("Edit semester");
        editSemester.setOnAction(e -> { if (semesterSelect.getValue() != null) showSemesterForm(semesterSelect.getValue()); });
        Button current = action("Set current");
        current.setOnAction(e -> {
            if (selectedSemesterId > 0) change("POST", "/semesters/" + selectedSemesterId + "/set-current", null, () -> loadSemesters(selectedSemesterId));
        });
        Button deleteSemester = action("Delete semester");
        deleteSemester.setOnAction(e -> {
            if (selectedSemesterId < 0) return;
            if (confirm("Delete semester and all its courses, results, and linked records?")) {
                change("DELETE", "/semesters/" + selectedSemesterId, null, () -> loadSemesters(-1));
            }
        });
        HBox semesters = new HBox(8, semesterSelect, editSemester, current, deleteSemester);
        semesters.setAlignment(Pos.CENTER_LEFT);
        getChildren().add(semesters);

        HBox stats = new HBox(22, semesterGpa, cgpa);
        stats.getStyleClass().add("content-card");
        getChildren().add(stats);
        Button summaryButton=action("GPA summary");
        summaryButton.setOnAction(e -> showGpaSummary());
        Button projectionButton=action("Project GPA");
        projectionButton.setOnAction(e -> showProjection());
        getChildren().add(new HBox(10, summaryButton, projectionButton));
        Label coursesTitle = new Label("Courses");
        coursesTitle.getStyleClass().add("card-heading");
        Button addCourse = action("+ Add course");
        addCourse.setOnAction(e -> { if (selectedSemesterId > 0) showCourseForm(null); else info("Create a semester first."); });
        HBox courseHeader = new HBox(14, coursesTitle, addCourse);
        courseHeader.setAlignment(Pos.CENTER_LEFT);
        courseSearch.setPromptText("Search course name or code...");
        courseSearch.setPrefWidth(260);
        courseSearch.setOnAction(e -> findCourse());
        Button searchButton = action("Search");
        searchButton.setOnAction(e -> findCourse());
        Button showAllButton = action("Show all");
        showAllButton.setOnAction(e -> { courseSearch.clear(); loadCourses(); });
        HBox courseSearchRow = new HBox(8, courseSearch, searchButton, showAllButton);
        courseSearchRow.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(courseHeader, courseSearchRow, courseList, status);
        status.getStyleClass().add("notice-text");
        loadSemesters(-1);
    }

    private void showGpaSummary() {
        work(() -> api.academicGet("/gpa/summary",session.accessToken()), data -> {
            StringBuilder message=new StringBuilder();
            message.append("Current CGPA: ").append(gradeText(data.path("cgpa")));
            message.append("\nTarget CGPA: ").append(gradeText(data.path("targetCgpa")));
            for(JsonNode semester:data.path("semesters")) {
                message.append("\n")
                    .append(semester.path("name").asText())
                    .append(" — GPA ").append(gradeText(semester.path("gpa")))
                    .append(" (credits: ").append(semester.path("credits").asText("0")).append(")");
            }
            info(message.toString());
        });
    }

    private void showProjection() {
        TextField creditHours=new TextField("3");
        TextField grade=new TextField("A");
        Dialog<ButtonType> form=dialog("GPA projection (estimate)");
        form.getDialogPane().setContent(fields("Hypothetical course credit hours",creditHours,
            "Expected letter grade",grade));
        if(form.showAndWait().orElse(ButtonType.CANCEL)!=ButtonType.OK)return;
        try {
            double credits=Double.parseDouble(creditHours.getText().trim());
            if(!Double.isFinite(credits)||credits<=0||credits>12)throw new IllegalArgumentException("Credits must be 0–12 (not zero)");
            String letter=grade.getText().trim().toUpperCase();
            if(letter.isBlank())throw new IllegalArgumentException("Enter a letter grade");
            ObjectNode payload=json.createObjectNode();
            var hypothetical=payload.putArray("hypotheticalCourses");
            var item=hypothetical.addObject();
            item.put("creditHours",credits);
            item.put("letterGrade",letter);
            work(() -> api.academicWrite("POST","/gpa/projection",payload,session.accessToken()), result ->
                info("Estimated CGPA: "+gradeText(result.path("projectedCgpa"))+
                    "\nEstimated semester GPA: "+gradeText(result.path("projectedSemesterGpa"))+
                    "\n\nProjection only. Your actual grades are unchanged."));
        } catch(Exception ex) {info("Invalid projection: "+ex.getMessage());}
    }

    private Button action(String label) {
        Button b = new Button(label);
        b.getStyleClass().add("outline-button");
        return b;
    }

    private Label title(String label) {
        Label l = new Label(label);
        l.getStyleClass().add("field-label");
        return l;
    }

    private <T> void work(Callable<T> job, Consumer<T> success) {
        Task<T> task = new Task<>() {
            @Override protected T call() throws Exception { return job.call(); }
        };
        task.setOnSucceeded(e -> success.accept(task.getValue()));
        task.setOnFailed(e -> status.setText("Error: " + task.getException().getMessage()));
        Thread t = new Thread(task, "nexora-academic-api");
        t.setDaemon(true);
        t.start();
    }

    private void change(String method, String path, ObjectNode body, Runnable after) {
        status.setText("Saving...");
        work(() -> api.academicWrite(method, path, body, session.accessToken()), result -> {
            status.setText("Saved successfully.");
            after.run();
        });
    }

    private void loadSemesters(long wantedId) {
        status.setText("Loading semesters...");
        work(() -> api.academicGet("/semesters", session.accessToken()), result -> {
            semesterSelect.getItems().clear();
            Choice selected = null;
            if (result.isArray()) for (JsonNode value : result) {
                long id = value.path("id").asLong();
                String label = value.path("name").asText() + (value.path("isCurrent").asBoolean(false) ? " ★ Current" : "");
                Choice choice = new Choice(id, label, value);
                semesterSelect.getItems().add(choice);
                if (id == wantedId) selected = choice;
            }
            if (selected == null && !semesterSelect.getItems().isEmpty()) selected = semesterSelect.getItems().getFirst();
            semesterSelect.setValue(selected);
            if (selected == null) {
                selectedSemesterId = -1;
                courseList.getChildren().setAll(new Label("No semesters yet. Create your first semester above."));
                semesterGpa.setText("Semester GPA: —");
                cgpa.setText("CGPA: —");
            }
            status.setText(semesterSelect.getItems().size() + " semester(s) loaded.");
        });
    }

    private void findCourse() {
        if (selectedSemesterId < 0) { info("Select a semester first."); return; }
        String query = courseSearch.getText().trim();
        if (query.isEmpty()) { loadCourses(); return; }
        long semesterId = selectedSemesterId;
        int requestId = ++courseViewRequestId;
        String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8);
        status.setText("Searching for " + query + "...");
        work(() -> api.academicGet("/courses/search?semesterId=" + semesterId + "&query=" + encoded,
                session.accessToken()), results -> {
            if (selectedSemesterId != semesterId || requestId != courseViewRequestId) return;
            courseList.getChildren().clear();
            if (!results.isArray() || results.isEmpty()) {
                courseList.getChildren().add(new Label("No matching courses. Try a name or part of a code."));
                status.setText("No courses found for: " + query);
                return;
            }
            for (JsonNode course : results) courseList.getChildren().add(courseRow(course));
            int count = results.size();
            status.setText(count + (count == 1 ? " course" : " courses") + " found for: " + query);
        });
    }

    private void loadCourses() {
        if (selectedSemesterId < 0) return;
        long semesterId = selectedSemesterId;
        int requestId = ++courseViewRequestId;
        courseList.getChildren().setAll(new Label("Loading courses..."));
        work(() -> api.academicGet("/courses?semesterId=" + semesterId, session.accessToken()), result -> {
            if (selectedSemesterId != semesterId || requestId != courseViewRequestId) return;
            courseList.getChildren().clear();
            if (!result.isArray() || result.isEmpty()) {
                courseList.getChildren().add(new Label("No courses in this semester yet. Click Add course."));
            } else {
                for (JsonNode course : result) courseList.getChildren().add(courseRow(course));
            }
            status.setText("Showing all courses (" + (result.isArray() ? result.size() : 0) + ").");
        });
        refreshGpa();
    }

    private void refreshGpa() {
        long id = selectedSemesterId;
        if (id < 0) return;
        work(() -> api.academicGet("/gpa/semesters/" + id, session.accessToken()), value -> {
            if (selectedSemesterId == id) semesterGpa.setText("Semester GPA: " + gradeText(value.path("gpa")));
        });
        work(() -> api.academicGet("/gpa/cgpa", session.accessToken()), value -> cgpa.setText("CGPA: " + gradeText(value.path("cgpa"))));
    }

    private String gradeText(JsonNode value) { return value.isMissingNode() || value.isNull() ? "—" : value.asText(); }

    private HBox courseRow(JsonNode course) {
        long id = course.path("id").asLong();
        JsonNode result = course.path("result");
        String grade = result.isMissingNode() || result.isNull() ? "No final grade" :
                result.path("letterGrade").asText("—") + (result.path("isFinal").asBoolean(false) ? " (Final)" : " (Draft)");
        Label info = new Label(course.path("courseCode").asText() + " — " + course.path("title").asText() +
                "\n" + course.path("creditHours").asText() + " credits  •  " + grade);
        info.setWrapText(true);
        VBox.setVgrow(info, Priority.ALWAYS);
        Button assessments = action("Assessments");
        assessments.setOnAction(e -> showAssessments(course));
        Button gradeButton = action("Grade");
        gradeButton.setOnAction(e -> gradeForm(course));
        Button edit = action("Edit");
        edit.setOnAction(e -> showCourseForm(course));
        Button delete = action("Delete");
        delete.setOnAction(e -> {
            if (confirm("Delete " + course.path("courseCode").asText() + " and its linked academic data?")) {
                change("DELETE", "/courses/" + id, null, this::loadCourses);
            }
        });
        HBox row = new HBox(8, info, assessments, gradeButton, edit, delete);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("content-card");
        HBox.setHgrow(info, Priority.ALWAYS);
        return row;
    }


    private void showAssessments(JsonNode course) {
        long courseId=course.path("id").asLong();
        Dialog<ButtonType> dlg=dialog("Assessments — "+course.path("courseCode").asText());
        VBox list=new VBox(10);
        Button add=action("+ Add assessment");
        add.setOnAction(e->{dlg.close();assessmentForm(courseId,null,()->showAssessments(course));});
        VBox wrapper=new VBox(12,add,list);
        wrapper.setPadding(new Insets(10));
        ScrollPane scroll=new ScrollPane(wrapper);
        scroll.setFitToWidth(true);scroll.setPrefViewportHeight(380);
        dlg.getDialogPane().setContent(scroll);
        work(()->api.academicGet("/courses/"+courseId+"/assessment-items",session.accessToken()),values->{
            list.getChildren().clear();
            if(!values.isArray() || values.isEmpty()) list.getChildren().add(new Label("No assessments yet."));
            else for(JsonNode item:values){
                Label summary=new Label(item.path("category").asText()+" · "+item.path("title").asText()
                    +" | "+item.path("marksObtained").asText("—")+"/"+item.path("totalMarks").asText()
                    +" | Weight: "+item.path("weightPercent").asText()+"%");
                summary.setWrapText(true);
                Button edit=action("Edit");edit.setOnAction(e->{dlg.close();assessmentForm(courseId,item,()->showAssessments(course));});
                Button delete=action("Delete");delete.setOnAction(e->{
                    if(!confirm("Delete this assessment?"))return;
                    dlg.close();
                    change("DELETE","/assessment-items/"+item.path("id").asLong(),null,()->showAssessments(course));
                });
                HBox line=new HBox(8,summary,edit,delete);line.setAlignment(Pos.CENTER_LEFT);
                HBox.setHgrow(summary,Priority.ALWAYS);list.getChildren().add(line);
            }
        });
        dlg.showAndWait();
    }

    private void assessmentForm(long courseId,JsonNode existing,Runnable after) {
        Dialog<ButtonType> dlg=dialog(existing==null?"Add assessment":"Edit assessment");
        TextField name=new TextField(existing==null?"":existing.path("title").asText());
        ComboBox<String> category=new ComboBox<>();
        category.getItems().addAll("ASSIGNMENT","QUIZ","MIDTERM","FINAL","PROJECT","LAB","OTHER");
        category.setValue(existing==null?"OTHER":existing.path("category").asText("OTHER"));
        TextField weight=new TextField(existing==null?"0":existing.path("weightPercent").asText());
        TextField total=new TextField(existing==null?"100":existing.path("totalMarks").asText());
        TextField obtained=new TextField(existing==null||existing.path("marksObtained").isNull()?"":existing.path("marksObtained").asText());
        dlg.getDialogPane().setContent(fields("Title",name,"Category",category,"Weight %",weight,"Total marks",total,"Marks obtained (optional)",obtained));
        if(dlg.showAndWait().orElse(ButtonType.CANCEL)!=ButtonType.OK)return;
        try{
            if(name.getText().isBlank())throw new IllegalArgumentException("Assessment title is required");
            ObjectNode body=json.createObjectNode();body.put("title",name.getText().trim());
            body.put("category",category.getValue());body.put("weightPercent",Double.parseDouble(weight.getText().trim()));
            body.put("totalMarks",Double.parseDouble(total.getText().trim()));
            if(!obtained.getText().isBlank())body.put("marksObtained",Double.parseDouble(obtained.getText().trim()));
            change(existing==null?"POST":"PUT",existing==null?"/courses/"+courseId+"/assessment-items":
                "/assessment-items/"+existing.path("id").asLong(),body,after);
        }catch(Exception ex){info("Invalid assessment: "+ex.getMessage());}
    }

    private void showSemesterForm(Choice existing) {
        JsonNode original = existing == null ? null : existing.data();
        Dialog<ButtonType> dialog = dialog(existing == null ? "New semester" : "Edit semester");
        TextField name = new TextField(original == null ? "" : original.path("name").asText());
        TextField number = new TextField(original == null ? "" : original.path("semesterNumber").isNull() ? "" : original.path("semesterNumber").asText());
        DatePicker start = new DatePicker(original == null ? LocalDate.now().withDayOfMonth(1) : LocalDate.parse(original.path("startDate").asText()));
        DatePicker end = new DatePicker(original == null ? LocalDate.now().plusMonths(4) : LocalDate.parse(original.path("endDate").asText()));
        TextField target = new TextField(original == null || original.path("targetGpa").isNull() ? "" : original.path("targetGpa").asText());
        dialog.getDialogPane().setContent(fields("Name", name, "Semester number (optional)", number, "Start date", start,
                "End date", end, "Target GPA (optional)", target));
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        try {
            if (name.getText().isBlank() || start.getValue() == null || end.getValue() == null) throw new IllegalArgumentException("Name and dates are required");
            ObjectNode body = json.createObjectNode();
            body.put("name", name.getText().trim());
            if (!number.getText().isBlank()) body.put("semesterNumber", Integer.parseInt(number.getText().trim()));
            body.put("startDate", start.getValue().toString());
            body.put("endDate", end.getValue().toString());
            if (!target.getText().isBlank()) body.put("targetGpa", Double.parseDouble(target.getText().trim()));
            long id = existing == null ? -1 : existing.id();
            change(existing == null ? "POST" : "PUT", existing == null ? "/semesters" : "/semesters/" + id,
                    body, () -> loadSemesters(id));
        } catch (Exception ex) { info("Invalid form: " + ex.getMessage()); }
    }

    private void showCourseForm(JsonNode existing) {
        Dialog<ButtonType> dialog = dialog(existing == null ? "Add course" : "Edit course");
        TextField code = new TextField(existing == null ? "" : existing.path("courseCode").asText());
        TextField name = new TextField(existing == null ? "" : existing.path("title").asText());
        TextField credits = new TextField(existing == null ? "3" : existing.path("creditHours").asText());
        TextField instructor = new TextField(existing == null ? "" : existing.path("instructorName").asText(""));
        TextField sessions = new TextField(existing == null || existing.path("expectedTotalSessions").isNull() ? "" : existing.path("expectedTotalSessions").asText());
        ComboBox<String> courseStatus = new ComboBox<>();
        courseStatus.getItems().addAll("ACTIVE", "COMPLETED", "WITHDRAWN", "INCOMPLETE");
        courseStatus.setValue(existing == null ? "ACTIVE" : existing.path("status").asText("ACTIVE"));
        dialog.getDialogPane().setContent(fields("Course code", code, "Course title", name, "Credit hours", credits,
                "Instructor (optional)", instructor, "Expected total sessions (optional)", sessions, "Course status", courseStatus));
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        try {
            if (code.getText().isBlank() || name.getText().isBlank()) throw new IllegalArgumentException("Code and title are required");
            ObjectNode body = json.createObjectNode();
            body.put("semesterId", selectedSemesterId);
            body.put("courseCode", code.getText().trim());
            body.put("title", name.getText().trim());
            body.put("creditHours", Double.parseDouble(credits.getText().trim()));
            if (!instructor.getText().isBlank()) body.put("instructorName", instructor.getText().trim());
            if (!sessions.getText().isBlank()) body.put("expectedTotalSessions", Integer.parseInt(sessions.getText().trim()));
            body.put("status", courseStatus.getValue());
            if (existing != null && !existing.path("repeatOfCourseId").isNull()) body.put("repeatOfCourseId", existing.path("repeatOfCourseId").asLong());
            if (existing != null && !existing.path("minAttendancePercent").isNull()) body.put("minAttendancePercent", existing.path("minAttendancePercent").asDouble());
            if (existing != null && !existing.path("color").isNull()) body.put("color", existing.path("color").asText());
            long id = existing == null ? -1 : existing.path("id").asLong();
            change(existing == null ? "POST" : "PUT", existing == null ? "/courses" : "/courses/" + id, body, this::loadCourses);
        } catch (Exception ex) { info("Invalid form: " + ex.getMessage()); }
    }

    private void gradeForm(JsonNode course) {
        Dialog<ButtonType> dialog = dialog("Set grade — " + course.path("courseCode").asText());
        JsonNode old = course.path("result");
        TextField letter = new TextField(old.isMissingNode() || old.isNull() ? "" : old.path("letterGrade").asText(""));
        TextField percent = new TextField(old.isMissingNode() || old.path("percentage").isNull() ? "" : old.path("percentage").asText());
        CheckBox isFinal = new CheckBox("Final result (include in GPA)");
        isFinal.setSelected(old.isMissingNode() || old.isNull() || old.path("isFinal").asBoolean(false));
        dialog.getDialogPane().setContent(fields("Letter grade (e.g., A, B+) OR percentage", letter, "Percentage (optional)", percent,
                "Result status", isFinal));
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        try {
            if (letter.getText().isBlank() && percent.getText().isBlank()) throw new IllegalArgumentException("Enter a grade or percentage");
            ObjectNode body = json.createObjectNode();
            if (!letter.getText().isBlank()) body.put("letterGrade", letter.getText().trim().toUpperCase());
            if (!percent.getText().isBlank()) body.put("percentage", Double.parseDouble(percent.getText().trim()));
            body.put("isFinal", isFinal.isSelected());
            change("PUT", "/courses/" + course.path("id").asLong() + "/result", body, this::loadCourses);
        } catch (Exception ex) { info("Invalid form: " + ex.getMessage()); }
    }

    private Dialog<ButtonType> dialog(String heading) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(heading);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dialog.getDialogPane().setMinWidth(420);
        return dialog;
    }

    private VBox fields(Object... inputs) {
        VBox items = new VBox(8);
        items.setPadding(new Insets(12));
        for (int i = 0; i < inputs.length; i += 2) {
            items.getChildren().add(title((String) inputs[i]));
            items.getChildren().add((javafx.scene.Node) inputs[i + 1]);
        }
        return items;
    }

    private void info(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    private boolean confirm(String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.YES, ButtonType.NO);
        alert.setHeaderText("Confirm deletion");
        Optional<ButtonType> answer = alert.showAndWait();
        return answer.isPresent() && answer.get() == ButtonType.YES;
    }
}
