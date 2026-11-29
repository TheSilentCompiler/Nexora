package com.nexora.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AttendanceUndoStackTest {
    @Test
    void lastEditIsUndoneFirst() {
        AttendanceUndoStack stack = new AttendanceUndoStack();
        var first = new AttendanceUndoStack.Change(1,"PRESENT",null,"ABSENT",null);
        var second = new AttendanceUndoStack.Change(2,"ABSENT","old","PRESENT","new");
        stack.push(10,first);
        stack.push(10,second);
        assertEquals(second,stack.peek(10));
        assertEquals(second,stack.pop(10));
        assertEquals(first,stack.pop(10));
        assertNull(stack.pop(10));
    }

    @Test
    void studentsHaveSeparateStacks() {
        AttendanceUndoStack stack = new AttendanceUndoStack();
        var alice = new AttendanceUndoStack.Change(3,"ABSENT",null,"PRESENT",null);
        var bob = new AttendanceUndoStack.Change(4,"PRESENT",null,"LATE",null);
        stack.push(1,alice);
        stack.push(2,bob);
        assertEquals(alice,stack.pop(1));
        assertEquals(bob,stack.pop(2));
    }

    @Test
    void onlyLastTwentyEditsAreRetained() {
        AttendanceUndoStack stack = new AttendanceUndoStack();
        for(int i=0;i<22;i++)
            stack.push(1,new AttendanceUndoStack.Change(i,"PRESENT",null,"ABSENT",null));
        for(int i=21;i>=2;i--)
            assertEquals(i,stack.pop(1).attendanceId());
        assertNull(stack.pop(1));
    }

    @Test
    void clearRemovesOneStudentsHistoryOnly() {
        AttendanceUndoStack stack = new AttendanceUndoStack();
        var change = new AttendanceUndoStack.Change(3,"ABSENT",null,"PRESENT",null);
        stack.push(1,change);
        stack.push(2,change);
        stack.clear(1);
        assertNull(stack.peek(1));
        assertEquals(change,stack.peek(2));
    }
}
