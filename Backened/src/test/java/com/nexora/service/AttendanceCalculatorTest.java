package com.nexora.service;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class AttendanceCalculatorTest {
    private final AttendanceCalculator calculator = new AttendanceCalculator();

    @Test
    void excludesExcusedAndCountsLateWithWeight() {
        var result = calculator.calculate(5, "CS-201", 6, 2, 1, 1,
                new BigDecimal("75.00"), new BigDecimal("1.0"), true, 16);
        assertEquals(9, result.countedSessions());
        assertEquals(new BigDecimal("7.0"), result.attendedWeight());
        assertEquals(new BigDecimal("77.78"), result.details().get("attendancePercent"));
        assertEquals(10, result.details().get("totalSessions"));
        assertEquals(4, result.details().get("maxAllowableAbsences"));
        assertEquals(2, result.details().get("remainingAbsences"));
        assertEquals(false, result.details().get("atRisk"));
    }

    @Test
    void canCountExcusedAndHalfWeightLate() {
        var result = calculator.calculate(5, "CS-202", 3, 1, 1, 1,
                new BigDecimal("75.00"), new BigDecimal("0.5"), false, null);
        assertEquals(6, result.countedSessions());
        assertEquals(new BigDecimal("75.00"), result.details().get("attendancePercent"));
        assertNull(result.details().get("maxAllowableAbsences"));
        assertNull(result.details().get("remainingAbsences"));
    }

    @Test
    void zeroSessionsHaveNoPercentageOrRisk() {
        var result = calculator.calculate(5, "CS-201", 0, 0, 0, 0,
                new BigDecimal("75.00"), BigDecimal.ONE, true, 32);
        assertNull(result.details().get("attendancePercent"));
        assertEquals(false, result.details().get("atRisk"));
    }

    @Test
    void belowMinimumMarksCourseAtRisk() {
        var result = calculator.calculate(5, "CS-201", 1, 1, 0, 0,
                new BigDecimal("75.00"), BigDecimal.ONE, true, 16);
        assertEquals(new BigDecimal("50.00"), result.details().get("attendancePercent"));
        assertEquals(true, result.details().get("atRisk"));
    }

    @Test
    void overallPercentageUsesAllSessionsNotMeanOfCoursePercentages() {
        var a = calculator.calculate(1, "CS-201", 3, 1, 0, 0,
                new BigDecimal("75.00"), BigDecimal.ONE, true, 16);
        var b = calculator.calculate(2, "CS-202", 2, 0, 0, 0,
                new BigDecimal("75.00"), BigDecimal.ONE, true, 16);
        assertEquals(new BigDecimal("83.33"), calculator.overallPercentage(List.of(a, b)));
        assertNull(calculator.overallPercentage(List.of()));
    }
}
