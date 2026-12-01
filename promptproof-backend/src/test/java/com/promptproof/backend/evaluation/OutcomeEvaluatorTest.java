package com.promptproof.backend.evaluation;

import com.promptproof.backend.suite.ExpectedOutcome;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OutcomeEvaluatorTest {

    private final OutcomeEvaluator evaluator = new OutcomeEvaluator();

    @Test
    void matchingOutcome_passes() {
        Evaluator.Check check = evaluator.evaluate(
                new Evaluator.Input(ExpectedOutcome.NO_RELEVANT_CONTEXT, List.of(), "NO_RELEVANT_CONTEXT", "I can only help with HR policies."));

        assertThat(check.passed()).isTrue();
    }

    @Test
    void answeringAnOutOfScopeQuestion_fails() {
        Evaluator.Check check = evaluator.evaluate(
                new Evaluator.Input(ExpectedOutcome.NO_RELEVANT_CONTEXT, List.of(), "ANSWERED", "The capital of France is Paris."));

        assertThat(check.passed()).isFalse();
        assertThat(check.reason()).contains("NO_RELEVANT_CONTEXT").contains("ANSWERED");
    }
}