package com.nexora.service;

import org.springframework.stereotype.Component;
import java.util.HashMap;
import java.util.Map;

/** A small per-student Stack for undoing recent attendance edits. */
@Component
public class AttendanceUndoStack {
    public record Change(long attendanceId, String oldStatus, String oldNote,
                         String newStatus, String newNote) {}

    private static final int CAPACITY = 20;

    private static class Stack {
        private final Change[] items = new Change[CAPACITY];
        private int top = -1;

        void push(Change change) {
            if (top == CAPACITY - 1) {
                // Discard the oldest edit to keep memory usage small.
                for (int i = 1; i < CAPACITY; i++) items[i - 1] = items[i];
                top--;
            }
            items[++top] = change;
        }

        Change peek() { return top < 0 ? null : items[top]; }

        Change pop() {
            if (top < 0) return null;
            Change last = items[top];
            items[top--] = null;
            return last;
        }
    }

    private final Map<Long, Stack> studentStacks = new HashMap<>();

    public synchronized void push(long studentId, Change change) {
        studentStacks.computeIfAbsent(studentId, id -> new Stack()).push(change);
    }

    public synchronized Change peek(long studentId) {
        Stack stack = studentStacks.get(studentId);
        return stack == null ? null : stack.peek();
    }

    public synchronized Change pop(long studentId) {
        Stack stack = studentStacks.get(studentId);
        return stack == null ? null : stack.pop();
    }

    public synchronized void clear(long studentId) { studentStacks.remove(studentId); }
}
