package com.nexora.service;

import com.nexora.algorithm.HashTable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Searches one student's semester courses, using the custom HashTable for exact codes. */
public class HashTableCourseLookup implements CourseLookup {
    private final HashTable<String, Map<String, Object>> coursesByCode = new HashTable<>();
    private final List<Map<String, Object>> allCourses;

    public HashTableCourseLookup(List<Map<String, Object>> rows) {
        this.allCourses = rows;
        for (Map<String, Object> course : rows) {
            String key = cleanCode(String.valueOf(course.get("courseCode")));
            if (!key.isEmpty()) coursesByCode.put(key, course);
        }
    }

    // "CS-201", "cs 201" and "CS201" become the same key: "CS201".
    static String cleanCode(String text) {
        if (text == null) return "";
        StringBuilder result = new StringBuilder();
        for (char c : text.toUpperCase(Locale.ROOT).toCharArray()) {
            if (Character.isLetterOrDigit(c)) result.append(c);
        }
        return result.toString();
    }

    static String cleanName(String text) {
        if (text == null) return "";
        return text.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    @Override
    public Map<String, Object> findByCode(String code) {
        return coursesByCode.get(cleanCode(code));
    }

    @Override
    public List<Map<String, Object>> search(String query) {
        String codeQuery = cleanCode(query);
        String nameQuery = cleanName(query);
        if (codeQuery.isEmpty() && nameQuery.isEmpty()) return List.of();

        // Exact course codes use the Hash Table: average O(1) once built.
        Map<String, Object> exact = findByCode(query);
        if (exact != null) return List.of(exact);

        // Partial codes and names use a simple scan: O(n).
        List<Map<String, Object>> matches = new ArrayList<>();
        for (Map<String, Object> course : allCourses) {
            String courseCode = cleanCode((String) course.get("courseCode"));
            String courseName = cleanName((String) course.get("title"));
            if ((!codeQuery.isEmpty() && courseCode.contains(codeQuery))
                    || (!nameQuery.isEmpty() && courseName.contains(nameQuery))) {
                matches.add(course);
            }
        }
        return matches;
    }
}
