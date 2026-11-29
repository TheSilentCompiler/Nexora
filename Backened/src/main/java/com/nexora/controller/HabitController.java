package com.nexora.controller;

import com.nexora.dto.response.ApiResponse;
import com.nexora.util.FeatureSupport;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.math.*;

@RestController
@RequestMapping("/api/v1")
public class HabitController {
    private final JdbcTemplate db;
    public HabitController(JdbcTemplate db){this.db=db;}
    public record HabitInput(String name,String category,String frequency,Integer targetPerWeek,BigDecimal dailyGoalValue,String unit,String reminderTime,Boolean isActive){}
    public record HabitLogInput(LocalDate logDate,BigDecimal value,Boolean completed,String note){}
    private Map<String,Object> one(long student,long id){return FeatureSupport.first(db,"""
        SELECT id,name,category,frequency,target_per_week targetPerWeek,daily_goal_value dailyGoalValue,unit,
            reminder_time reminderTime,is_active isActive FROM habits WHERE student_id=? AND id=?
        """,student,id);}
    private void check(HabitInput v){
        FeatureSupport.value(v.name(),"Habit name",100);
        String f=FeatureSupport.choice(v.frequency(),"DAILY","DAILY","WEEKLY_TARGET");
        FeatureSupport.choice(v.category(),"CUSTOM","STUDYING","READING","EXERCISE","SLEEP","WATER","MEDITATION","CODING","CUSTOM");
        if(f.equals("WEEKLY_TARGET")&&(v.targetPerWeek()==null||v.targetPerWeek()<1||v.targetPerWeek()>7))throw FeatureSupport.bad("Weekly target must be 1 to 7");
        if(v.dailyGoalValue()!=null&&v.dailyGoalValue().signum()<=0)throw FeatureSupport.bad("Daily goal must be positive");
        if(v.reminderTime()!=null&&!v.reminderTime().isBlank())try{LocalTime.parse(v.reminderTime());}catch(Exception e){throw FeatureSupport.bad("Time must be HH:mm:ss");}
    }
    @GetMapping("/habits")public ApiResponse<?> habits(Authentication a,@RequestParam(defaultValue="false")boolean activeOnly){
        return ApiResponse.ok("Habits",FeatureSupport.rows(db,"""
            SELECT id,name,category,frequency,target_per_week targetPerWeek,daily_goal_value dailyGoalValue,unit,
            reminder_time reminderTime,is_active isActive FROM habits WHERE student_id=?
            """+(activeOnly?" AND is_active=1":"")+" ORDER BY id DESC",FeatureSupport.student(a)));
    }
    @GetMapping("/habits/{id}")public ApiResponse<?> habit(Authentication a,@PathVariable long id){return ApiResponse.ok("Habit",one(FeatureSupport.student(a),id));}
    @PostMapping("/habits")@Transactional public ResponseEntity<?> create(Authentication a,@RequestBody HabitInput v){
        long student=FeatureSupport.student(a);check(v);
        long id=FeatureSupport.insert(db,"""
            INSERT INTO habits(student_id,name,category,frequency,target_per_week,daily_goal_value,unit,reminder_time,is_active)
            VALUES(?,?,?,?,?,?,?,?,?)
            """,student,v.name().trim(),FeatureSupport.choice(v.category(),"CUSTOM","STUDYING","READING","EXERCISE","SLEEP","WATER","MEDITATION","CODING","CUSTOM"),
            v.frequency()==null?"DAILY":v.frequency(),v.targetPerWeek(),v.dailyGoalValue(),v.unit(),
            v.reminderTime()==null||v.reminderTime().isBlank()?null:Time.valueOf(LocalTime.parse(v.reminderTime())),v.isActive()==null||v.isActive());
        return ResponseEntity.status(201).body(ApiResponse.ok("Habit created",one(student,id)));
    }
    @PutMapping("/habits/{id}")@Transactional public ApiResponse<?> update(Authentication a,@PathVariable long id,@RequestBody HabitInput v){
        long student=FeatureSupport.student(a);one(student,id);check(v);
        db.update("""
            UPDATE habits SET name=?,category=?,frequency=?,target_per_week=?,daily_goal_value=?,unit=?,reminder_time=?,is_active=?
            WHERE student_id=? AND id=?
            """,v.name().trim(),FeatureSupport.choice(v.category(),"CUSTOM","STUDYING","READING","EXERCISE","SLEEP","WATER","MEDITATION","CODING","CUSTOM"),
            v.frequency()==null?"DAILY":v.frequency(),v.targetPerWeek(),v.dailyGoalValue(),v.unit(),
            v.reminderTime()==null||v.reminderTime().isBlank()?null:Time.valueOf(LocalTime.parse(v.reminderTime())),v.isActive()==null||v.isActive(),student,id);
        return ApiResponse.ok("Habit updated",one(student,id));
    }
    @DeleteMapping("/habits/{id}")@Transactional public ApiResponse<?> remove(Authentication a,@PathVariable long id){
        long student=FeatureSupport.student(a);one(student,id);db.update("DELETE FROM habits WHERE student_id=? AND id=?",student,id);
        return ApiResponse.ok("Habit deleted",null);
    }
    @PutMapping("/habits/{id}/logs")@Transactional public ApiResponse<?> log(Authentication a,@PathVariable long id,@RequestBody HabitLogInput v){
        long student=FeatureSupport.student(a);var habit=one(student,id);if(v.logDate()==null)throw FeatureSupport.bad("Log date is required");
        if(v.value()!=null&&v.value().signum()<0)throw FeatureSupport.bad("Value must be nonnegative");
        BigDecimal value=v.value()==null?BigDecimal.ONE:v.value(),goal=(BigDecimal)habit.get("dailyGoalValue");
        boolean completed=goal==null?Boolean.TRUE.equals(v.completed()):value.compareTo(goal)>=0;
        db.update("""
            INSERT INTO habit_logs(habit_id,log_date,value,completed,note)VALUES(?,?,?,?,?)
            ON DUPLICATE KEY UPDATE value=VALUES(value),completed=VALUES(completed),note=VALUES(note)
            """,id,v.logDate(),value,completed,v.note());
        return ApiResponse.ok("Habit log saved",FeatureSupport.first(db,
            "SELECT id,habit_id habitId,log_date logDate,value,completed,note FROM habit_logs WHERE habit_id=? AND log_date=?",id,v.logDate()));
    }
    @GetMapping("/habits/{id}/logs")public ApiResponse<?> logs(Authentication a,@PathVariable long id,
            @RequestParam(required=false)LocalDate from,@RequestParam(required=false)LocalDate to){
        one(FeatureSupport.student(a),id);
        return ApiResponse.ok("Habit logs",FeatureSupport.rows(db,"""
            SELECT id,habit_id habitId,log_date logDate,value,completed,note FROM habit_logs
            WHERE habit_id=? AND log_date BETWEEN ? AND ? ORDER BY log_date DESC
            """,id,from==null?LocalDate.of(2000,1,1):from,to==null?LocalDate.of(2100,1,1):to));
    }
    @DeleteMapping("/habits/{id}/logs/{date}")public ApiResponse<?> deleteLog(Authentication a,@PathVariable long id,@PathVariable LocalDate date){
        one(FeatureSupport.student(a),id);db.update("DELETE FROM habit_logs WHERE habit_id=? AND log_date=?",id,date);return ApiResponse.ok("Log removed",null);
    }
    @GetMapping("/habits/{id}/progress")public ApiResponse<?> progress(Authentication a,@PathVariable long id){
        long student=FeatureSupport.student(a);var habit=one(student,id);
        var logs=FeatureSupport.rows(db,"SELECT log_date logDate,completed,value FROM habit_logs WHERE habit_id=? ORDER BY log_date",id);
        Set<LocalDate> done=new HashSet<>();List<Map<String,Object>> daily=new ArrayList<>();
        for(var row:logs){if(Boolean.TRUE.equals(row.get("completed")))done.add(LocalDate.parse((String)row.get("logDate")));daily.add(row);}
        var today=LocalDate.now(ZoneId.of("Asia/Karachi"));
        LocalDate cursor=done.contains(today)?today:today.minusDays(1);int current=0;
        while(done.contains(cursor)){current++;cursor=cursor.minusDays(1);}
        int longest=0,run=0;LocalDate prev=null;
        for(var date:done.stream().sorted().toList()){run=prev!=null&&prev.plusDays(1).equals(date)?run+1:1;longest=Math.max(longest,run);prev=date;}
        Map<String,Object> out=new LinkedHashMap<>();out.put("currentStreak",current);out.put("longestStreak",longest);
        out.put("currentWeekStreak",0);out.put("completedDays",done.size());out.put("completionRate",logs.isEmpty()?null:
            BigDecimal.valueOf(done.size()*100.0/logs.size()).setScale(2,RoundingMode.HALF_UP));
        out.put("thisWeekCompleted",done.stream().filter(d->!d.isBefore(today.with(java.time.DayOfWeek.MONDAY))).count());
        out.put("targetPerWeek",habit.get("targetPerWeek"));out.put("daily",daily);
        return ApiResponse.ok("Habit progress",out);
    }
}
