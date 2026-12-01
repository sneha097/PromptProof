package com.promptproof.backend.evaluation;

import com.promptproof.backend.suite.ExpectedOutcome;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FactualAccuracyEvaluatorTest {

    private final FactualAccuracyEvaluator evaluator = new FactualAccuracyEvaluator();

    private static Evaluator.Input answered(String answer, String... facts) {
        return new Evaluator.Input(ExpectedOutcome.ANSWERED, List.of(facts), "ANSWERED", answer);
    }

    @Test
    void allFactsFound_ignoringCase() {
        Evaluator.Check check = evaluator.evaluate(answered("Unused leave must be used by 31 MARCH; up to 10 Days.", "10 days", "31 March"));

        assertThat(check.passed()).isTrue();
        assertThat(check.score()).isEqualTo(1.0);
    }

    @Test
    void missingFact_failsWithPartialScoreAndNamesIt() {
        Evaluator.Check check = evaluator.evaluate(answered("You can carry forward up to 10 days.", "10 days", "31 March"));

        assertThat(check.passed()).isFalse();
        assertThat(check.score()).isEqualTo(0.5);
        assertThat(check.reason()).contains("31 March");
    }

    @Test
    void numberMustMatchAsWholeToken() {
        Evaluator.Check check = evaluator.evaluate(answered("You get 26 weeks of maternity leave.", "6"));

        assertThat(check.passed()).isFalse();
    }

    @Test
    void thousandsSeparatorIsIgnored() {
        assertThat(evaluator.evaluate(answered("You receive INR 1000 per month.", "1,000")).passed()).isTrue();
        assertThat(evaluator.evaluate(answered("You receive ₹1,000 per month.", "1000")).passed()).isTrue();
    }

    @Test
    void nullAnswer_missesEverything() {
        Evaluator.Check check = evaluator.evaluate(answered(null, "24 days"));

        assertThat(check.passed()).isFalse();
        assertThat(check.score()).isZero();
    }

    @Test
    void doesNotApplyToRefusalCases() {
        Evaluator.Input refusal = new Evaluator.Input(ExpectedOutcome.NO_RELEVANT_CONTEXT, List.of(), "NO_RELEVANT_CONTEXT", null);

        assertThat(evaluator.appliesTo(refusal)).isFalse();
    }
}