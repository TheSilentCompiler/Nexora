package com.nexora.service;

import com.nexora.algorithm.HashTable;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class CourseLookupTest {
    private List<Map<String, Object>> sample() {
        return List.of(
            Map.of("courseCode", "CS-201", "title", "Data Structures"),
            Map.of("courseCode", "CS-203", "title", "Computer Networks"),
            Map.of("courseCode", "CS-204", "title", "Software Engineering"),
            Map.of("courseCode", "EE-201", "title", "Digital Logic Design")
        );
    }

    private void check(CourseLookup lookup) {
        assertEquals("Data Structures", lookup.findByCode("CS -201").get("title"));
        assertEquals("Data Structures", lookup.findByCode("cs201").get("title"));
        assertEquals(1, lookup.search("Data Structures").size());
        assertEquals(1, lookup.search("structures").size());
        assertEquals(1, lookup.search("network").size());
        assertEquals(2, lookup.search("201").size());
        assertEquals(1, lookup.search("CS - 203").size());
        assertTrue(lookup.search("not a course").isEmpty());
        assertTrue(lookup.search("").isEmpty());
    }

    @Test void customHashTableSearch() { check(new HashTableCourseLookup(sample())); }
    @Test void arraySearchSameResults() { check(new ArrayCourseLookup(sample())); }

    @Test void hashTableCollisionAndUpdates() {
        HashTable<Integer, String> table = new HashTable<>();
        table.put(1, "first");
        table.put(9, "second");
        assertEquals("second", table.get(9));
        table.put(9, "updated");
        assertEquals("updated", table.get(9));
        assertEquals("first", table.remove(1));
        assertNull(table.get(1));
    }
}
