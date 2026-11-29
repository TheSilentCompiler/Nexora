package com.nexora.ui;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.nexora.ui.api.ApiClient;
import com.nexora.ui.session.SessionManager;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

public class ModulesView extends VBox {
    private final String module;
    private final ApiClient api;
    private final SessionManager session;
    private final ObjectMapper mapper=new ObjectMapper();
    private final VBox content=new VBox(10);
    private final Label status=new Label();
    private String mode="";
    private record Choice(long id,String name){@Override public String toString(){return name;}}
    public ModulesView(String module,ApiClient api,SessionManager session){
        this.module=module;this.api=api;this.session=session;
        setSpacing(16);setPadding(new Insets(0,0,30,0));
        HBox toolbar=new HBox(8);toolbar.setAlignment(Pos.CENTER_LEFT);
        Label introduction=new Label(description());introduction.getStyleClass().add("subtle-text");introduction.setWrapText(true);
        getChildren().add(introduction);
        if(module.equals("Assignments")){
            Button assignments=button("Assignments"),tasks=button("Personal tasks");
            assignments.setOnAction(e->{mode="assignments";reload();});tasks.setOnAction(e->{mode="personal-tasks";reload();});
            toolbar.getChildren().addAll(assignments,tasks);mode="assignments";
        }
        if(canCreate()){
            Button add=button("+ Add new");add.setOnAction(e->form(null));toolbar.getChildren().add(add);
        }
        if(module.equals("Attendance")){
            Button undo=button("Undo last edit");
            undo.setOnAction(e->{
                status.setText("Undoing...");
                async(()->api.moduleWrite("POST","/attendance/undo-last-edit",null,session.accessToken()),result->{
                    reload();
                    info("Your most recent attendance edit was undone.");
                });
            });
            toolbar.getChildren().add(undo);
        }
        Button refresh=button("Refresh");refresh.setOnAction(e->reload());toolbar.getChildren().add(refresh);
        getChildren().addAll(toolbar,status,content);status.getStyleClass().add("notice-text");
        if (Set.of("Attendance", "Assignments", "Quizzes").contains(module)) {
            getChildren().add(automaticIntegrationPreview());
        }
        if(module.equals("Analytics")) {
            Button load=button("Load all summaries");load.setOnAction(e->analytics());
            getChildren().add(2,load);
        }
        if(module.equals("DSA Showcase")) {
            ComboBox<String> algorithms=new ComboBox<>();
            algorithms.getItems().addAll("MIN_HEAP", "STACK", "QUEUE", "LINKED_LIST", "HASH_TABLE", "BST", "AVL_TREE", "MERGE_SORT", "QUICK_SORT", "LINEAR_SEARCH", "BINARY_SEARCH", "BFS", "DFS", "FACTORIAL_RECURSION");
            algorithms.getSelectionModel().selectFirst();
            TextField numbers=new TextField("5,2,9,1");numbers.setPromptText("Numbers separated by commas");
            numbers.setPrefWidth(280);TextField target=new TextField("5");target.setPrefWidth(70);target.setPromptText("Target");
            Button run=button("Run demo");run.setOnAction(e->{
                try{
                    ObjectNode payload=mapper.createObjectNode();payload.put("algorithm",algorithms.getValue());
                    var values=payload.putArray("array");
                    List<Integer> numbersList = new ArrayList<>();
                    for(String part:numbers.getText().split(","))if(!part.isBlank()){
                        int number=Integer.parseInt(part.trim());
                        values.add(number);
                        numbersList.add(number);
                    }
                    int targetValue=Integer.parseInt(target.getText().trim());
                    payload.put("target",targetValue);
                    if(algorithms.getValue().equals("BFS") || algorithms.getValue().equals("DFS")){
                        payload.put("start",numbersList.isEmpty()?targetValue:numbersList.getFirst());
                        payload.put("directed",false);
                        var edges=payload.putArray("edges");
                        for(int i=1;i<numbersList.size();i++){
                            var edge=edges.addArray();
                            edge.add(numbersList.get(i-1));
                            edge.add(numbersList.get(i));
                        }
                    }
                    status.setText("Running...");
                    async(()->api.moduleWrite("POST","/dsa/run",payload,session.accessToken()),result->{
                        status.setText("Algorithm: "+result.path("algorithm").asText()+" | "+result.path("timeComplexity").asText());
                        content.getChildren().clear();
                        for(JsonNode step:result.path("steps")){
                            content.getChildren().add(label(step.path("stepNumber").asText()+". "+step.path("description").asText()+
                                " | "+step.path("state").toString(),"subtle-text"));
                        }
                        content.getChildren().add(label("Result: "+result.path("result").toString(),"field-label"));
                    });
                }catch(Exception err){info("Use comma-separated integers and a numeric target.");}
            });
            HBox inputs=new HBox(8,algorithms,numbers,target,run);inputs.setAlignment(Pos.CENTER_LEFT);
            getChildren().add(2,inputs);
        }
        if(module.equals("Analytics"))analytics();else reload();
    }
    private VBox automaticIntegrationPreview() {
        String title = switch (module) {
            case "Attendance" -> "Automatic attendance";
            case "Assignments" -> "Automatic assignment tracking";
            default -> "Automatic quiz tracking";
        };
        String message = switch (module) {
            case "Attendance" -> "A future version may connect to Sukkur IBA's Oracle CMS through an "
                    + "officially authorized API or approved import. No live CMS connection is available today.";
            case "Assignments" -> "A future version may import deadlines from an approved e-learning "
                    + "integration. For now, add and manage assignments manually.";
            default -> "A future version may import quiz schedules from an approved e-learning "
                    + "integration. For now, add quizzes and marks manually.";
        };
        Label titleLabel = label(title, "coming-soon-title");
        Label statusLabel = label("COMING SOON", "coming-soon-tag");
        HBox header = new HBox(12, titleLabel, statusLabel);
        header.setAlignment(Pos.CENTER_LEFT);
        Label messageLabel = label(message, "coming-soon-description");
        VBox banner = new VBox(12, header, messageLabel);
        banner.getStyleClass().add("coming-soon-card");
        return banner;
    }

    private void analytics(){
        content.getChildren().setAll(label("Loading analytics...","subtle-text"));
        String[] paths={"/analytics/gpa-trend","/analytics/attendance","/analytics/assignments","/analytics/quizzes","/analytics/habits","/fitness/summary"};
        content.getChildren().clear();
        for(String path:paths)async(()->api.academicGet(path,session.accessToken()),data->{
            VBox box=new VBox(8,label(path.substring(1).replace('/', ' ').toUpperCase(),"card-heading"),
                label(data.toPrettyString(),"subtle-text"));box.getStyleClass().add("content-card");content.getChildren().add(box);
        });
    }
    private Button button(String title){Button b=new Button(title);b.getStyleClass().add("outline-button");return b;}
    private String description(){return switch(module){
        case "Attendance"->"Record attendance manually and monitor your percentages and remaining absences.";
        case "Assignments"->"Manage assignments and personal tasks. The scheduler prioritizes them automatically.";
        case "Task Scheduler"->"Live custom MinHeap priority queue. Quizzes never enter this queue.";
        case "Quizzes"->"Track quizzes and marks separately from the task scheduler.";
        case "Habits"->"Create daily habits, record progress and view streaks.";
        case "Fitness"->"Record workouts and activity duration.";
        case "Analytics"->"Live charts and summaries based on saved data.";
        case "Calendar"->"Upcoming assignments, personal tasks and quizzes from your real records.";
        case "Notifications"->"In-app reminders generated by the backend.";
        case "DSA Showcase"->"Run sample algorithms and see the output from your Spring Boot backend.";
        default->"Nexora";};}
    private boolean canCreate(){return Set.of("Attendance","Assignments","Quizzes","Habits","Fitness").contains(module);}
    private String endpoint(){return switch(module){
        case "Attendance"->"/attendance-sessions?size=100";
        case "Assignments"->"/"+mode+"?size=100";
        case "Task Scheduler"->"/scheduler/queue";
        case "Quizzes"->"/quizzes?size=100";
        case "Habits"->"/habits";
        case "Fitness"->"/fitness-activities?size=100";
        case "Analytics"->"/analytics/gpa-trend";
        case "Calendar"->"/calendar/upcoming?days=30";
        case "Notifications"->"/notifications?size=100";
        default->"/dsa/algorithms";
    };}
    private <T>void async(Callable<T> work,Consumer<T> done){
        Task<T> task=new Task<>(){@Override protected T call()throws Exception{return work.call();}};
        task.setOnSucceeded(e->done.accept(task.getValue()));
        task.setOnFailed(e->status.setText("Error: "+task.getException().getMessage()));
        Thread t=new Thread(task,"nexora-module-request");t.setDaemon(true);t.start();
    }
    private void reload(){
        content.getChildren().setAll(new Label("Loading..."));status.setText("");
        async(()->api.academicGet(endpoint(),session.accessToken()),data->{
            content.getChildren().clear();
            JsonNode items=data.isArray()?data:data.path("items");
            if(items.isArray())for(JsonNode item:items)content.getChildren().add(row(item));
            if(content.getChildren().isEmpty())content.getChildren().add(new Label("No records yet."));
            if(module.equals("Attendance")){
                async(()->api.academicGet("/attendance/summary",session.accessToken()),sum->{
                    JsonNode p=sum.path("overallPercent");
                    status.setText("Overall attendance: "+(p.isNull()?"Not recorded":p.asText()+"%"));
                    for(JsonNode c:sum.path("courses")){
                        Label summary=new Label(c.path("courseCode").asText()+": "+c.path("attendancePercent").asText("—")+
                            "% | Remaining absences: "+c.path("remainingAbsences").asText("—")+(c.path("atRisk").asBoolean()?" | AT RISK":""));
                        summary.setWrapText(true);content.getChildren().add(summary);
                    }
                });
            }
        });
    }
    private Pane row(JsonNode value){
        VBox details=new VBox(5);details.getChildren().addAll(label(primary(value),"field-label"),label(secondary(value),"subtle-text"));
        HBox box=new HBox(8);box.setAlignment(Pos.CENTER_LEFT);HBox.setHgrow(details,Priority.ALWAYS);
        box.getStyleClass().add("content-card");box.getChildren().add(details);
        String base=module.equals("Assignments")?"/"+mode:module.equals("Attendance")?"/attendance-sessions":module.equals("Quizzes")?"/quizzes":module.equals("Habits")?"/habits":"/notifications";
        long id=value.path("id").asLong(-1);
        if(module.equals("Assignments")&&id>0){
            Button edit=button("Edit");edit.setOnAction(e->form(value));box.getChildren().add(edit);
            boolean completed="COMPLETED".equals(value.path("status").asText());
            Button done=button(completed?"Reopen":"Mark complete");
            done.setOnAction(e->change("PATCH",base+"/"+id+"/status",object("status",completed?"PENDING":"COMPLETED")));
            box.getChildren().add(done);
        }else if(module.equals("Task Scheduler")&&id>0){
            String type=value.path("type").asText();
            if(type.equals("ASSIGNMENT")||type.equals("PERSONAL_TASK")){
                String taskPath=type.equals("ASSIGNMENT")?"/assignments/":"/personal-tasks/";
                Button done=button("Mark complete");
                done.setOnAction(e->change("PATCH",taskPath+id+"/status",object("status","COMPLETED")));
                box.getChildren().add(done);
            }
        }else if(module.equals("Quizzes")&&id>0){
            Button edit=button("Edit");edit.setOnAction(e->form(value));box.getChildren().add(edit);
            boolean completed=value.path("isCompleted").asBoolean(false);
            Button done=button(completed?"Reopen quiz":"Mark complete");
            done.setOnAction(e->{
                ObjectNode body=mapper.createObjectNode();
                body.put("completed",!completed);
                change("PATCH","/quizzes/"+id+"/completion",body);
            });
            box.getChildren().add(done);
        }else if(module.equals("Habits")&&id>0){
            Button log=button("Log today");log.setOnAction(e->logHabit(value));box.getChildren().add(log);
            Button edit=button("Edit");edit.setOnAction(e->form(value));box.getChildren().add(edit);
            Button progress=button("Streak");progress.setOnAction(e->async(()->api.academicGet("/habits/"+id+"/progress",session.accessToken()),s->
                info("Current streak: "+s.path("currentStreak").asText()+" day(s)\nLongest: "+s.path("longestStreak").asText())));
            box.getChildren().add(progress);
        }else if(module.equals("Fitness")&&id>0){
            Button edit=button("Edit");edit.setOnAction(e->form(value));box.getChildren().add(edit);
        }else if(module.equals("Attendance")&&id>0){
            Button edit=button("Edit");edit.setOnAction(e->form(value));box.getChildren().add(edit);
        }else if(module.equals("Notifications")&&id>0){
            Button read=button("Mark read");read.setOnAction(e->change("PATCH",base+"/"+id+"/read",null));box.getChildren().add(read);
        }
        if(Set.of("Attendance","Assignments","Quizzes","Habits","Fitness","Notifications").contains(module)&&id>0){
            Button delete=button("Delete");delete.setOnAction(e->{
                Alert confirm=new Alert(Alert.AlertType.CONFIRMATION,"Delete this record?",ButtonType.YES,ButtonType.NO);
                if(confirm.showAndWait().orElse(ButtonType.NO)==ButtonType.YES)change("DELETE",base+"/"+id,null);
            });box.getChildren().add(delete);
        }
        // Quiz actions live below the description so narrow windows never truncate labels.
        // FlowPane wraps buttons to a second line when necessary.
        if (module.equals("Quizzes")) {
            FlowPane actions = new FlowPane(8, 8);
            actions.setAlignment(Pos.CENTER_RIGHT);
            for (int i = 1; i < box.getChildren().size(); i++) {
                javafx.scene.Node node = box.getChildren().get(i);
                if (node instanceof Button button) {
                    button.setMinWidth(Region.USE_PREF_SIZE);
                }
            }
            List<javafx.scene.Node> actionButtons = new ArrayList<>(box.getChildren().subList(1, box.getChildren().size()));
            box.getChildren().clear();
            actions.getChildren().addAll(actionButtons);
            VBox quizCard = new VBox(12, details, actions);
            quizCard.getStyleClass().add("content-card");
            quizCard.setMaxWidth(Double.MAX_VALUE);
            return quizCard;
        }
        return box;
    }
    private Label label(String text,String style){Label l=new Label(text);l.setWrapText(true);l.getStyleClass().add(style);return l;}
    private String primary(JsonNode r){return switch(module){
        case "Attendance"->r.path("courseCode").asText()+" · "+r.path("sessionDate").asText()+" · "+r.path("status").asText();
        case "Task Scheduler"->"#"+r.path("rank").asText()+" · "+r.path("title").asText();
        case "Calendar"->r.path("title").asText();
        case "Fitness"->r.path("activityType").asText();
        case "Notifications"->r.path("title").asText();
        case "DSA Showcase"->r.path("name").asText();
        default->r.path("title").asText(r.path("name").asText());};}
    private String secondary(JsonNode r){return switch(module){
        case "Attendance"->"Session "+r.path("sessionNumber").asText();
        case "Assignments"->r.path("status").asText()+" · Due: "+LocalTimeFormat.show(r.path("dueAt").asText(""))+" · "+r.path("importance").asText();
        case "Task Scheduler"->r.path("type").asText()+" · Priority score: "+r.path("priorityScore").asText()+" · "+r.path("urgencyBucket").asText();
        case "Quizzes"->QuizStatusText.status(
                r.path("isCompleted").asBoolean(false),
                r.path("scheduledAt").asText(""),
                r.path("deadlineAt").asText(""))+
                " · "+r.path("courseCode").asText()+" · "+
                LocalTimeFormat.show(QuizStatusText.effectiveDate(
                    r.path("scheduledAt").asText(""), r.path("deadlineAt").asText("")))+
                " · Marks: "+(r.path("percentage").isNull()?"Not entered":r.path("percentage").asText()+"%");
        case "Habits"->r.path("category").asText()+" · "+r.path("frequency").asText();
        case "Fitness"->r.path("activityDate").asText()+" · "+r.path("durationMinutes").asText()+" minutes";
        case "Calendar"->r.path("eventType").asText()+" · "+LocalTimeFormat.show(r.path("startAt").asText(""));
        case "Notifications"->"Source: "+LocalTimeFormat.source(r.path("relatedEntityType").asText(""))+" · "+LocalTimeFormat.message(r.path("message").asText())+" · Read: "+r.path("isRead").asText();
        case "DSA Showcase"->r.path("timeComplexity").asText()+" · "+r.path("description").asText();
        default->"";};}
    private void change(String method,String path,ObjectNode data){
        status.setText("Saving...");async(()->api.moduleWrite(method,path,data,session.accessToken()),result->{status.setText("Saved.");reload();});
    }
    private ObjectNode object(String field,String value){ObjectNode n=mapper.createObjectNode();n.put(field,value);return n;}
    private void info(String text){new Alert(Alert.AlertType.INFORMATION,text,ButtonType.OK).showAndWait();}
    private void logHabit(JsonNode habit){
        Dialog<ButtonType> d=new Dialog<>();d.setTitle("Log habit");d.getDialogPane().getButtonTypes().addAll(ButtonType.OK,ButtonType.CANCEL);
        TextField value=new TextField("1");value.setPromptText("Progress value");
        VBox form=new VBox(10,new Label("Progress for "+habit.path("name").asText()+" today"),value);
        form.setPadding(new Insets(12));d.getDialogPane().setContent(form);
        if(d.showAndWait().orElse(ButtonType.CANCEL)!=ButtonType.OK)return;
        try{ObjectNode body=mapper.createObjectNode();body.put("logDate",LocalDate.now().toString());body.put("value",Double.parseDouble(value.getText()));body.put("completed",true);
            change("PUT","/habits/"+habit.path("id").asLong()+"/logs",body);
        }catch(Exception ex){info("Enter a numeric progress value.");}
    }
    private record Field(String key,String label,String type){}
    private List<Field> fields(){return switch(module){
        case "Attendance"->List.of(new Field("courseId","Course","course"),new Field("sessionDate","Session date (YYYY-MM-DD)","date"),
            new Field("sessionNumber","Session number","number"),new Field("status","Status","attendanceStatus"),new Field("note","Note","text"));
        case "Assignments"->mode.equals("assignments")?
            List.of(new Field("courseId","Course","course"),new Field("title","Title","text"),new Field("description","Description","text"),
            new Field("dueAt","Deadline (e.g. 30 Nov 2026, 08:00 PM; optional)","localTime"),new Field("importance","Importance","importance"),new Field("status","Status","workStatus")):
            List.of(new Field("title","Title","text"),new Field("description","Description","text"),new Field("dueAt","Deadline (e.g. 30 Nov 2026, 08:00 PM; optional)","localTime"),
            new Field("importance","Importance","importance"),new Field("status","Status","workStatus"));
        case "Quizzes"->List.of(new Field("courseId","Course","course"),new Field("title","Title","text"),
            new Field("scheduledAt","Scheduled time (e.g. 30 Nov 2026, 08:00 PM; optional)","localTime"),new Field("deadlineAt","Deadline (e.g. 30 Nov 2026, 08:00 PM; optional)","localTime"),
            new Field("marksObtained","Marks obtained (optional)","decimal"),new Field("totalMarks","Total marks (optional)","decimal"),
            new Field("attemptNumber","Attempt number","number"),new Field("notes","Notes","text"));
        case "Fitness"->List.of(new Field("activityType","Activity type","text"),new Field("activityDate","Date (YYYY-MM-DD)","date"),
            new Field("durationMinutes","Duration in minutes","number"),new Field("notes","Notes","text"));
        case "Habits"->List.of(new Field("name","Name","text"),new Field("category","Category","category"),
            new Field("frequency","Frequency","frequency"),new Field("targetPerWeek","Weekly target (if applicable)","number"),
            new Field("dailyGoalValue","Daily goal (optional)","decimal"),new Field("unit","Unit","text"));
        default->List.of();};}
    private void form(JsonNode existing){
        Dialog<ButtonType> dialog=new Dialog<>();dialog.setTitle(existing==null?"Create record":"Edit record");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK,ButtonType.CANCEL);
        VBox fields=new VBox(7);fields.setPadding(new Insets(16));fields.setPrefWidth(420);
        Map<String,Control> controls=new LinkedHashMap<>();
        for(Field f:fields()){
            fields.getChildren().add(label(f.label(),"field-label"));Control c;
            if(f.type().equals("course")){
                ComboBox<Choice> cb=new ComboBox<>();cb.setPrefWidth(390);cb.setPromptText("Loading courses...");
                c=cb;async(()->api.academicGet("/courses",session.accessToken()),rows->{
                    for(JsonNode row:rows){Choice choice=new Choice(row.path("id").asLong(),row.path("courseCode").asText()+" · "+row.path("title").asText());
                        cb.getItems().add(choice);if(existing!=null&&choice.id()==existing.path("courseId").asLong())cb.setValue(choice);}
                    if(existing==null&&!cb.getItems().isEmpty())cb.getSelectionModel().selectFirst();
                });
            }else if(Set.of("attendanceStatus","importance","workStatus","category","frequency").contains(f.type())){
                ComboBox<String> cb=new ComboBox<>();List<String> values=switch(f.type()){
                    case "attendanceStatus"->List.of("PRESENT","ABSENT","LATE","EXCUSED");
                    case "importance"->List.of("LOW","MEDIUM","HIGH","CRITICAL");
                    case "workStatus"->List.of("PENDING","IN_PROGRESS","COMPLETED");
                    case "category"->List.of("STUDYING","READING","EXERCISE","SLEEP","WATER","MEDITATION","CODING","CUSTOM");
                    default->List.of("DAILY","WEEKLY_TARGET");};
                cb.getItems().setAll(values);cb.setValue(existing==null?values.getFirst():existing.path(f.key()).asText(values.getFirst()));cb.setMaxWidth(Double.MAX_VALUE);c=cb;
            }else{
                TextField tf=new TextField();tf.setPrefWidth(390);String start=existing==null?"":existing.path(f.key()).asText("");
                if((f.key().equals("sessionDate")||f.key().equals("activityDate"))&&existing==null)start=LocalDate.now().toString();
                if(f.key().equals("sessionNumber")&&existing==null)start="1";
                if(f.key().equals("attemptNumber")&&existing==null)start="1";
                if(f.type().equals("localTime")){
                    tf.setPromptText("30 Nov 2026, 08:00 PM");
                    if(!start.isBlank())start=LocalTimeFormat.show(start);
                }
                tf.setText(start);c=tf;
            }
            controls.put(f.key(),c);fields.getChildren().add(c);
        }
        ScrollPane scroller=new ScrollPane(fields);scroller.setFitToWidth(true);scroller.setPrefViewportHeight(420);dialog.getDialogPane().setContent(scroller);
        if(dialog.showAndWait().orElse(ButtonType.CANCEL)!=ButtonType.OK)return;
        try{
            ObjectNode data=mapper.createObjectNode();
            for(Field f:fields()){
                Control control=controls.get(f.key());String value;
                if(control instanceof TextField t)value=t.getText().trim();
                else if(control instanceof ComboBox<?> cb){Object sel=cb.getValue();value=sel instanceof Choice ch?Long.toString(ch.id()):sel==null?"":sel.toString();}
                else value="";
                if(value.isBlank()){data.putNull(f.key());continue;}
                if(f.type().equals("number")||f.type().equals("course"))data.put(f.key(),Long.parseLong(value));
                else if(f.type().equals("decimal"))data.put(f.key(),Double.parseDouble(value));
                else if(f.type().equals("localTime"))data.put(f.key(),LocalTimeFormat.toIso(value));
                else data.put(f.key(),value);
            }
            String endpoint=module.equals("Attendance")?"/attendance-sessions":module.equals("Assignments")?"/"+mode:
                module.equals("Quizzes")?"/quizzes":module.equals("Fitness")?"/fitness-activities":"/habits";
            change(existing==null?"POST":"PUT",endpoint+(existing==null?"":"/"+existing.path("id").asLong()),data);
        }catch(Exception ex){info("Invalid form data: "+ex.getMessage());}
    }
}
