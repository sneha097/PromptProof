package com.promptproof.backend.judge;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Pure agreement statistics between human labels and judge verdicts. No Spring, no database. */
public final class CalibrationMetrics {

    /** A calibration only counts if at least this share of items was actually graded. */
    public static final double MIN_GRADED_SHARE = 0.9;

    private CalibrationMetrics() {
    }

    /**
     * @param exactAgreement    share of graded items where the judge chose the same label as the human
     * @param passFailAgreement share where both agree on pass (CORRECT) vs not; what decisive mode depends on
     * @param falsePasses       judge said CORRECT, human did not: the dangerous error, hides real bugs
     * @param falseFails        human said CORRECT, judge did not: annoying but safe
     */
    public record Metrics(int total, int graded, Double exactAgreement, Double passFailAgreement,
                          int falsePasses, int falseFails) {

        public boolean meets(double minAgreement) {
            return total > 0
                    && graded >= Math.ceil(total * MIN_GRADED_SHARE)
                    && passFailAgreement != null
                    && passFailAgreement >= minAgreement;
        }
    }

    public static Metrics compute(List<CalibrationItem> items) {
        List<CalibrationItem> graded = items.stream().filter(CalibrationItem::isGraded).toList();
        int exact = 0;
        int passFail = 0;
        int falsePasses = 0;
        int falseFails = 0;
        for (CalibrationItem item : graded) {
            if (item.getJudgeLabel() == item.getHumanLabel()) {
                exact++;
            }
            boolean humanPass = item.getHumanLabel() == JudgeVerdict.Label.CORRECT;
            boolean judgePass = item.getJudgeLabel() == JudgeVerdict.Label.CORRECT;
            if (humanPass == judgePass) {
                passFail++;
            } else if (judgePass) {
                falsePasses++;
            } else {
                falseFails++;
            }
        }
        Double exactAgreement = graded.isEmpty() ? null : round(exact / (double) graded.size());
        Double passFailAgreement = graded.isEmpty() ? null : round(passFail / (double) graded.size());
        return new Metrics(items.size(), graded.size(), exactAgreement, passFailAgreement, falsePasses, falseFails);
    }

    /** Rows: human label. Columns: judge label. Every cell present, zeros included. */
    public static Map<String, Map<String, Long>> confusion(List<CalibrationItem> items) {
        Map<String, Map<String, Long>> matrix = new LinkedHashMap<>();
        for (JudgeVerdict.Label human : JudgeVerdict.Label.values()) {
            Map<String, Long> row = new LinkedHashMap<>();
            for (JudgeVerdict.Label judge : JudgeVerdict.Label.values()) {
                row.put(judge.name(), 0L);
            }
            matrix.put(human.name(), row);
        }
        items.stream().filter(CalibrationItem::isGraded).forEach(item ->
                matrix.get(item.getHumanLabel().name()).merge(item.getJudgeLabel().name(), 1L, Long::sum));
        return matrix;
    }

    private static double round(double value) {
        return Math.round(value * 10_000) / 10_000.0;
    }
}