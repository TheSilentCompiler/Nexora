package com.nexora.controller;

import com.nexora.dto.response.ApiResponse;
import com.nexora.util.FeatureSupport;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;
import java.time.*;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class FitnessController {
    private final JdbcTemplate db;
    public FitnessController(JdbcTemplate db){this.db=db;}
    public record Input(Long habitId,String activityType,LocalDate activityDate,Integer durationMinutes,String notes){}
    private void validate(long student,Input v){
        FeatureSupport.value(v.activityType(),"Activity type",60);
        if(v.activityDate()==null||v.durationMinutes()==null||v.durationMinutes()<1||v.durationMinutes()>1440)throw FeatureSupport.bad("Valid activity date and 1..1440 minutes required");
        if(v.notes()!=null&&v.notes().length()>255)throw FeatureSupport.bad("Notes too long");
        if(v.habitId()!=null)FeatureSupport.require(db,"habits",student,v.habitId());
    }
    private String sql(){return """
        SELECT id,habit_id habitId,activity_type activityType,activity_date activityDate,
        duration_minutes durationMinutes,notes FROM fitness_activities WHERE student_id=?
        """;}
    private Map<String,Object> item(long student,long id){return FeatureSupport.first(db,sql()+" AND id=?",student,id);}
    @GetMapping("/fitness-activities")public ApiResponse<?> list(Authentication a,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size){
        return ApiResponse.ok("Activities",FeatureSupport.page(FeatureSupport.rows(db,sql()+" ORDER BY activity_date DESC,id DESC",FeatureSupport.student(a)),page,size));
    }
    @PostMapping("/fitness-activities")@Transactional public ResponseEntity<?> create(Authentication a,@RequestBody Input v){
        long student=FeatureSupport.student(a);validate(student,v);
        long id=FeatureSupport.insert(db,"""
            INSERT INTO fitness_activities(student_id,habit_id,activity_type,activity_date,duration_minutes,notes)
            VALUES(?,?,?,?,?,?)
            """,student,v.habitId(),v.activityType().trim(),v.activityDate(),v.durationMinutes(),v.notes());
        return ResponseEntity.status(201).body(ApiResponse.ok("Activity created",item(student,id)));
    }
    @PutMapping("/fitness-activities/{id}")@Transactional public ApiResponse<?> update(Authentication a,@PathVariable long id,@RequestBody Input v){
        long student=FeatureSupport.student(a);item(student,id);validate(student,v);
        db.update("""
            UPDATE fitness_activities SET habit_id=?,activity_type=?,activity_date=?,duration_minutes=?,notes=?
            WHERE student_id=? AND id=?
            """,v.habitId(),v.activityType().trim(),v.activityDate(),v.durationMinutes(),v.notes(),student,id);
        return ApiResponse.ok("Activity updated",item(student,id));
    }
    @DeleteMapping("/fitness-activities/{id}")public ApiResponse<?> remove(Authentication a,@PathVariable long id){
        long student=FeatureSupport.student(a);item(student,id);
        db.update("DELETE FROM fitness_activities WHERE student_id=? AND id=?",student,id);return ApiResponse.ok("Activity deleted",null);
    }
    @GetMapping("/fitness/summary")public ApiResponse<?> summary(Authentication a,
       @RequestParam(required=false)LocalDate from,@RequestParam(required=false)LocalDate to){
        long student=FeatureSupport.student(a);LocalDate end=to==null?LocalDate.now():to,start=from==null?end.minusDays(7):from;
        var rows=FeatureSupport.rows(db,"SELECT activity_type activityType,duration_minutes durationMinutes,activity_date activityDate FROM fitness_activities WHERE student_id=? AND activity_date BETWEEN ? AND ?",student,start,end);
        int minutes=0;Set<String> days=new HashSet<>();Map<String,Integer> byType=new LinkedHashMap<>();
        for(var row:rows){int duration=((Number)row.get("durationMinutes")).intValue();minutes+=duration;days.add((String)row.get("activityDate"));byType.merge((String)row.get("activityType"),duration,Integer::sum);}
        List<Map<String,Object>> types=new ArrayList<>();for(var e:byType.entrySet())types.add(Map.of("activityType",e.getKey(),"minutes",e.getValue()));
        var result=new LinkedHashMap<String,Object>();result.put("totalMinutes",minutes);result.put("activityCount",rows.size());
        result.put("activeDays",days.size());result.put("weeklyGoalMinutes",null);result.put("byType",types);
        return ApiResponse.ok("Fitness summary",result);
    }
}
