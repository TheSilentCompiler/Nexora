package com.nexora.service;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class TaskPriorityServiceTest {
    private Map<String,Object> task(long id, int score, String due) {
        Map<String,Object> t = new HashMap<>();
        t.put("id", id);
        t.put("type", "ASSIGNMENT");
        t.put("priorityScore", score);
        t.put("dueAt", due);
        t.put("importance", "HIGH");
        t.put("createdAt", "2026-11-17T00:00:00Z");
        return t;
    }

    @Test public void higherScoreRanksFirst() {
        List<Map<String,Object>> input = new ArrayList<>();
        input.add(task(1, 20, null));
        input.add(task(2, 80, "2026-12-01T00:00:00Z"));
        input.add(task(3, 50, "2026-11-30T00:00:00Z"));
        List<Map<String,Object>> ranked = new TaskPriorityService().order(input, 3);
        assertEquals(2L, ranked.get(0).get("id"));
        assertEquals(3L, ranked.get(1).get("id"));
        assertEquals(1L, ranked.get(2).get("id"));
        assertEquals(1, ranked.get(0).get("rank"));
    }

    @Test public void earlierDeadlineBreaksTie() {
        List<Map<String,Object>> input = new ArrayList<>();
        input.add(task(1, 80, "2026-12-10T00:00:00Z"));
        input.add(task(2, 80, "2026-12-01T00:00:00Z"));
        List<Map<String,Object>> ranked = new TaskPriorityService().order(input, 1);
        assertEquals(2L, ranked.getFirst().get("id"));
    }
}
