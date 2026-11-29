package com.nexora.util;

import com.nexora.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import java.time.*;
import java.sql.*;
import java.util.*;
import java.math.*;

public final class FeatureSupport {
    private FeatureSupport() {}
    public static ApiException bad(String message) { return new ApiException(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR",message); }
    public static ApiException missing() { return new ApiException(HttpStatus.NOT_FOUND,"NOT_FOUND","Record not found"); }
    public static ApiException rule(String message) { return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,"BUSINESS_RULE_VIOLATION",message); }
    public static long student(org.springframework.security.core.Authentication a) { return Long.parseLong(a.getName()); }
    public static void require(JdbcTemplate db, String table, long student, long id) {
        if (!Set.of("courses", "assignments", "personal_tasks", "quizzes", "attendance_sessions", "habits", "notifications").contains(table)) throw bad("Unsupported resource");
        Integer count = db.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE student_id=? AND id=?", Integer.class, student, id);
        if (count == null || count == 0) throw missing();
    }
    public static String value(String value, String name, int limit) {
        if (value == null || value.isBlank() || value.trim().length() > limit) throw bad(name + " must be 1 to " + limit + " characters");
        return value.trim();
    }
    public static String choice(String value, String fallback, String... allowed) {
        String v = value == null ? fallback : value.toUpperCase(Locale.ROOT);
        if (!Arrays.asList(allowed).contains(v)) throw bad("Unsupported value: " + v);
        return v;
    }
    public static Timestamp stamp(String value) {
        if (value == null || value.isBlank()) return null;
        try { return Timestamp.from(Instant.parse(value)); } catch (Exception e) { throw bad("Use UTC ISO-8601 time, e.g. 2026-11-20T10:00:00Z"); }
    }
    public static String utc(Object value) {
        if (value == null) return null;
        if (value instanceof Timestamp ts) return ts.toInstant().toString();
        if (value instanceof LocalDateTime dt) return dt.toInstant(ZoneOffset.UTC).toString();
        return value.toString();
    }
    public static Map<String,Object> clean(Map<String,Object> row) {
        Map<String,Object> out = new LinkedHashMap<>();
        for (var e : row.entrySet()) {
            Object v = e.getValue();
            if (v instanceof Timestamp || v instanceof LocalDateTime) v = utc(v);
            else if (v instanceof java.sql.Date date) v = date.toLocalDate().toString();
            else if (v instanceof Boolean) { }
            else if ((e.getKey().startsWith("is") || e.getKey().equals("completed")) && v instanceof Number number) v = number.intValue() != 0;
            out.put(e.getKey(), v);
        }
        return out;
    }
    public static long insert(JdbcTemplate db,String sql,Object... params) {
        KeyHolder keys=new GeneratedKeyHolder();
        db.update(connection->{
            var ps=connection.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);
            for(int i=0;i<params.length;i++)ps.setObject(i+1,params[i]);
            return ps;
        },keys);
        if(keys.getKey()==null)throw new IllegalStateException("Insert did not return an ID");
        return keys.getKey().longValue();
    }
    public static Map<String,Object> first(JdbcTemplate db, String sql, Object... params) {
        var rows = db.queryForList(sql, params);
        if (rows.isEmpty()) throw missing();
        return clean(rows.getFirst());
    }
    public static List<Map<String,Object>> rows(JdbcTemplate db, String sql, Object... params) {
        return db.queryForList(sql, params).stream().map(FeatureSupport::clean).toList();
    }
    public static Map<String,Object> page(List<Map<String,Object>> rows,int page,int size) {
        if (page < 0 || size < 1 || size > 100) throw bad("Page must be >= 0 and size 1..100");
        int start = (int)Math.min((long)rows.size(), (long)page * size);
        int end = Math.min(rows.size(), start + size);
        return Map.of("items",rows.subList(start,end),"page",page,"size",size,"totalItems",rows.size(),"totalPages",(rows.size()+size-1)/size);
    }
    public static String status(String stored,String due) {
        return !"COMPLETED".equals(stored) && due != null && Instant.parse(due).isBefore(Instant.now()) ? "OVERDUE" : stored;
    }
    public static int weight(String importance) { return switch(importance) {case "CRITICAL"->4;case "HIGH"->3;case "MEDIUM"->2;default->1;}; }
    public static String bucket(String due) {
        if (due == null) return "NO_DEADLINE";
        long seconds=Duration.between(Instant.now(), Instant.parse(due)).getSeconds();
        if (seconds < 0) return "OVERDUE";
        if (seconds <= 86400) return "DUE_TODAY";
        if (seconds <= 259200) return "DUE_SOON";
        if (seconds <= 604800) return "THIS_WEEK";
        return "LATER";
    }
    public static int score(String importance, String due) {
        int urgency = switch(bucket(due)){case "OVERDUE"->60;case "DUE_TODAY"->50;case "DUE_SOON"->35;case "THIS_WEEK"->20;case "LATER"->5;default->0;};
        return weight(importance)*10+urgency;
    }
}
