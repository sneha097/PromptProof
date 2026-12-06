package com.promptproof.backend.evaluation;

import com.promptproof.backend.suite.ExpectedOutcome;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class EvaluationServiceSupersedeTest {

    /** A stand-in for the LLM judge: says CORRECT, and supersedes the fact matcher when decisive. */
    private static Evaluator judge(boolean decisive) {
        return new Evaluator() {
            public String name() { return "llm_judge"; }
            public boolean appliesTo(Input input) { return true; }
            public Check evaluate(Input input) { return new Check("llm_judge", true, 1.0, "CORRECT: same meaning", !decisive); }
            public Set<String> supersedes() { return Set.of(FactualAccuracyEvaluator.NAME); }
        };
    }

    // "two" vs "2": the literal matcher fails this correct answer.
    private static final Evaluator.Input INPUT = new Evaluator.Input(ExpectedOutcome.ANSWERED,
            List.of("2 consecutive working days"), "ANSWERED", "After two consecutive working days.");

    private static Evaluator.Check factualCheck(List<Evaluator.Check> checks) {
        return checks.stream().filter(c -> c.evaluator().equals(FactualAccuracyEvaluator.NAME)).findFirst().orElseThrow();
    }

    @Test
    void decisiveJudge_makesFactMatchingAdvisory() {
        EvaluationService service = new EvaluationService(
                List.of(new OutcomeEvaluator(), new FactualAccuracyEvaluator(), judge(true)));

        Evaluator.Check factual = factualCheck(service.evaluate(INPUT));

        assertThat(factual.passed()).isFalse();
        assertThat(factual.advisory()).isTrue();
        assertThat(factual.reason()).contains("superseded");
    }

    @Test
    void advisoryJudge_leavesFactMatchingDecisive() {
        EvaluationService service = new EvaluationService(
                List.of(new OutcomeEvaluator(), new FactualAccuracyEvaluator(), judge(false)));

        assertThat(factualCheck(service.evaluate(INPUT)).advisory()).isFalse();
    }
}