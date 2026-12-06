package com.promptproof.backend.judge;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.promptproof.backend.judge.JudgeVerdict.Label.CORRECT;
import static com.promptproof.backend.judge.JudgeVerdict.Label.INCORRECT;
import static com.promptproof.backend.judge.JudgeVerdict.Label.PARTIALLY_CORRECT;
import static org.assertj.core.api.Assertions.assertThat;

class CalibrationMetricsTest {

    private static CalibrationItem item(String key, JudgeVerdict.Label human, JudgeVerdict.Label judge) {
        return new CalibrationItem(key, "q", "reference", "answer", human, judge, judge == null ? null : 0.5,
                judge == null ? null : "reason", judge == null ? "quota" : null);
    }

    @Test
    void separatesExactAgreementFromPassFailAgreement() {
        CalibrationMetrics.Metrics metrics = CalibrationMetrics.compute(List.of(
                item("A", CORRECT, CORRECT),
                item("B", PARTIALLY_CORRECT, INCORRECT),  // labels differ, but both are "fail"
                item("C", INCORRECT, INCORRECT),
                item("D", CORRECT, CORRECT)));

        assertThat(metrics.exactAgreement()).isEqualTo(0.75);
        assertThat(metrics.passFailAgreement()).isEqualTo(1.0);
    }

    @Test
    void countsFalsePassesAndFalseFailsSeparately() {
        CalibrationMetrics.Metrics metrics = CalibrationMetrics.compute(List.of(
                item("A", INCORRECT, CORRECT),            // false pass: the dangerous one
                item("B", CORRECT, PARTIALLY_CORRECT),    // false fail
                item("C", CORRECT, CORRECT),
                item("D", INCORRECT, INCORRECT)));

        assertThat(metrics.falsePasses()).isEqualTo(1);
        assertThat(metrics.falseFails()).isEqualTo(1);
        assertThat(metrics.passFailAgreement()).isEqualTo(0.5);
        assertThat(CalibrationMetrics.confusion(List.of(item("A", INCORRECT, CORRECT)))
                .get("INCORRECT").get("CORRECT")).isEqualTo(1L);
    }

    @Test
    void tooManyUngradedItems_cannotBeTrusted_evenWithPerfectAgreement() {
        CalibrationMetrics.Metrics metrics = CalibrationMetrics.compute(List.of(
                item("A", CORRECT, CORRECT),
                item("B", INCORRECT, INCORRECT),
                item("C", CORRECT, null),
                item("D", CORRECT, null)));

        assertThat(metrics.graded()).isEqualTo(2);
        assertThat(metrics.passFailAgreement()).isEqualTo(1.0);
        assertThat(metrics.meets(0.85)).isFalse();  // 2 of 4 graded is below the 90% minimum
    }
}