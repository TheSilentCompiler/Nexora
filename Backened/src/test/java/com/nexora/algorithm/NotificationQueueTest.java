package com.nexora.algorithm;

import org.junit.jupiter.api.Test;
import java.util.NoSuchElementException;
import static org.junit.jupiter.api.Assertions.*;

class NotificationQueueTest {
    @Test
    void sendsInFirstInFirstOutOrder() {
        CustomQueue<String> queue = new CustomQueue<>();
        queue.enqueue("Assignment due");
        queue.enqueue("Task reminder");
        queue.enqueue("Upcoming quiz");
        assertEquals(3, queue.size());
        assertEquals("Assignment due", queue.peek());
        assertEquals("Assignment due", queue.dequeue());
        assertEquals("Task reminder", queue.dequeue());
        assertEquals("Upcoming quiz", queue.dequeue());
        assertTrue(queue.isEmpty());
    }

    @Test
    void emptyQueueCannotDequeue() {
        CustomQueue<String> queue = new CustomQueue<>();
        assertThrows(NoSuchElementException.class, queue::dequeue);
    }

    @Test
    void queueCanBeReusedAfterBecomingEmpty() {
        CustomQueue<Integer> queue = new CustomQueue<>();
        queue.enqueue(10);
        assertEquals(10, queue.dequeue());
        queue.enqueue(20);
        assertEquals(20, queue.peek());
        assertEquals(20, queue.dequeue());
    }
}
