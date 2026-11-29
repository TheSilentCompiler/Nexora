package com.nexora.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Alternative to the Hash Table: all lookups are linear array scans. */
public class ArrayCourseLookup implements CourseLookup {
    private final Object[] courses;

    public ArrayCourseLookup(List<Map<String, Object>> rows) {
        courses = rows.toArray();
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> findByCode(String code) {
        String wanted = HashTableCourseLookup.cleanCode(code);
        for (Object value : courses) {
            Map<String, Object> course = (Map<String, Object>) value;
            if (wanted.equals(HashTableCourseLookup.cleanCode((String) course.get("courseCode")))) return course;
        }
        return null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> search(String query) {
        String codeQuery = HashTableCourseLookup.cleanCode(query);
        String nameQuery = HashTableCourseLookup.cleanName(query);
        if (codeQuery.isEmpty() && nameQuery.isEmpty()) return List.of();

        // Match the same behavior as the Hash Table implementation.
        Map<String, Object> exact = findByCode(query);
        if (exact != null) return List.of(exact);

        List<Map<String, Object>> matches = new ArrayList<>();
        for (Object value : courses) {
            Map<String, Object> course = (Map<String, Object>) value;
            String code = HashTableCourseLookup.cleanCode((String) course.get("courseCode"));
            String name = HashTableCourseLookup.cleanName((String) course.get("title"));
            if ((!codeQuery.isEmpty() && code.contains(codeQuery))
                    || (!nameQuery.isEmpty() && name.contains(nameQuery))) {
                matches.add(course);
            }
        }
        return matches;
    }
}
