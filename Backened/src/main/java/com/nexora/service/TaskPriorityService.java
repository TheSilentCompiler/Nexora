package com.nexora.service;

import com.nexora.algorithm.MinHeap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * The scheduling algorithm is plain Java. It knows nothing about HTTP or MySQL.
 * The controller loads tasks; this class orders them with our custom MinHeap.
 */
public class TaskPriorityService {

    // Positive means "a" goes after "b" in the MinHeap.
    private int compareTasks(Map<String, Object> a, Map<String, Object> b) {
        // Higher priority score wins.
        int scoreA = ((Number) a.get("priorityScore")).intValue();
        int scoreB = ((Number) b.get("priorityScore")).intValue();
        if (scoreA != scoreB) return Integer.compare(scoreB, scoreA);

        // If scores match, earlier deadlines win. Undated tasks go last.
        String dueA = textOr(a.get("dueAt"), "9999");
        String dueB = textOr(b.get("dueAt"), "9999");
        int byDeadline = dueA.compareTo(dueB);
        if (byDeadline != 0) return byDeadline;

        // If deadlines match, more important items win.
        int weightA = weight((String) a.get("importance"));
        int weightB = weight((String) b.get("importance"));
        if (weightA != weightB) return Integer.compare(weightB, weightA);

        // Stable, predictable tie-breaking for the remaining equal items.
        int byCreation = textOr(a.get("createdAt"), "")
                .compareTo(textOr(b.get("createdAt"), ""));
        if (byCreation != 0) return byCreation;

        int byType = ((String) a.get("type")).compareTo((String) b.get("type"));
        if (byType != 0) return byType;

        long idA = ((Number) a.get("id")).longValue();
        long idB = ((Number) b.get("id")).longValue();
        return Long.compare(idA, idB);
    }

    private String textOr(Object value, String fallback) {
        return value == null ? fallback : value.toString();
    }

    private int weight(String importance) {
        if ("CRITICAL".equals(importance)) return 4;
        if ("HIGH".equals(importance)) return 3;
        if ("MEDIUM".equals(importance)) return 2;
        return 1;
    }

    public List<Map<String, Object>> order(List<Map<String, Object>> items, int limit) {
        Comparator<Map<String, Object>> rule = this::compareTasks;
        MinHeap<Map<String, Object>> heap = new MinHeap<>(rule, items);
        List<Map<String, Object>> sorted = new ArrayList<>();

        while (!heap.isEmpty() && sorted.size() < limit) {
            Map<String, Object> task = heap.extractMin();
            task.put("rank", sorted.size() + 1);
            sorted.add(task);
        }
        return sorted;
    }
}
