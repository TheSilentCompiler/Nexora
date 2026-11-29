package com.nexora.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Plain Java attendance mathematics. No SQL, controllers or Spring annotations.
 * The controller reads counts from MySQL and passes them to this class.
 */
public class AttendanceCalculator {

    // Keeps the public API data separate from numbers needed for the overall average.
    public record Result(Map<String, Object> details, int countedSessions, BigDecimal attendedWeight) {}

    public Result calculate(long courseId, String courseCode,
                            int present, int absent, int late, int excused,
                            BigDecimal minimumPercent, BigDecimal lateWeight,
                            boolean excludeExcused, Integer expectedTotalSessions) {
        // Excused sessions are ignored when the university policy enables exclusion.
        int counted = present + absent + late + (excludeExcused ? 0 : excused);
        BigDecimal attended = BigDecimal.valueOf(present + (excludeExcused ? 0 : excused))
                .add(lateWeight.multiply(BigDecimal.valueOf(late)));
        BigDecimal percent = counted == 0 ? null : attended
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(counted), 2, RoundingMode.HALF_UP);

        Integer maximumAbsences = null;
        if (expectedTotalSessions != null) {
            maximumAbsences = BigDecimal.valueOf(expectedTotalSessions)
                    .multiply(BigDecimal.ONE.subtract(minimumPercent.divide(BigDecimal.valueOf(100))))
                    .setScale(0, RoundingMode.FLOOR).intValue();
        }

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("courseId", courseId);
        output.put("courseCode", courseCode);
        output.put("present", present);
        output.put("absent", absent);
        output.put("late", late);
        output.put("excused", excused);
        output.put("totalSessions", present + absent + late + excused);
        output.put("attendancePercent", percent);
        output.put("minPercent", minimumPercent);
        output.put("expectedTotalSessions", expectedTotalSessions);
        output.put("maxAllowableAbsences", maximumAbsences);
        output.put("remainingAbsences", maximumAbsences == null ? null : Math.max(0, maximumAbsences - absent));
        output.put("atRisk", percent != null && percent.compareTo(minimumPercent) < 0);
        return new Result(output, counted, attended);
    }

    // Weighted by the number of counted sessions, not average(course percentages).
    public BigDecimal overallPercentage(List<Result> courses) {
        BigDecimal attended = BigDecimal.ZERO;
        int counted = 0;
        for (Result course : courses) {
            attended = attended.add(course.attendedWeight());
            counted += course.countedSessions();
        }
        if (counted == 0) return null;
        return attended.multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(counted), 2, RoundingMode.HALF_UP);
    }
}
