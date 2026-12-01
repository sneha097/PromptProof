package com.promptproof.backend.evaluation;

import com.promptproof.backend.suite.ExpectedOutcome;

import java.util.List;

/** One way of judging an answer. New evaluators are new classes; the runner never changes (Strategy pattern). */
public interface Evaluator {

    String name();

    boolean appliesTo(Input input);

    Check evaluate(Input input);

    /** Everything an evaluator may look at. */
    record Input(ExpectedOutcome expectedOutcome, List<String> expectedFacts, String actualOutcome, String answer) {
    }

    /** One evaluator's verdict: passed or not, a 0..1 score, and a human-readable reason. */
    record Check(String evaluator, boolean passed, double score, String reason) {

        public static Check pass(String evaluator, String reason) {
            return new Check(evaluator, true, 1.0, reason);
        }

        public static Check fail(String evaluator, double score, String reason) {
            return new Check(evaluator, false, score, reason);
        }
    }
}