package com.promptproof.backend.evaluation;

import com.promptproof.backend.suite.ExpectedOutcome;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EvaluationServiceTest {

    private static Evaluator unavailable() {
        return new Evaluator() {
            public String name() { return "flaky"; }
            public boolean appliesTo(Input input) { return true; }
            public Check evaluate(Input input) { throw new EvaluatorUnavailableException("quota exceeded"); }
        };
    }

    @Test
    void unavailableEvaluator_isSkipped_othersStillDecide() {
        EvaluationService service = new EvaluationService(List.of(new OutcomeEvaluator(), unavailable()));

        List<Evaluator.Check> checks = service.evaluate(
                new Evaluator.Input(ExpectedOutcome.ANSWERED, List.of("24 days"), "ANSWERED", "24 days"));

        assertThat(checks).extracting(Evaluator.Check::evaluator).containsExactly(OutcomeEvaluator.NAME);
    }
}