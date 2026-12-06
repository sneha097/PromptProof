package com.promptproof.backend.evaluation;

import com.promptproof.backend.suite.ExpectedOutcome;

import java.util.List;
import java.util.Set;

/** One way of judging an answer. New evaluators are new classes; the runner never changes (Strategy pattern). */
public interface Evaluator {

    String name();

    boolean appliesTo(Input input);

    /** May throw EvaluatorUnavailableException; the check is then skipped, never guessed. */
    Check evaluate(Input input);

    /**
     * Evaluators whose checks become advisory when this evaluator's check is decisive.
     * Lets a calibrated semantic judge replace a literal matcher without either knowing about the runner.
     */
    default Set<String> supersedes() {
        return Set.of();
    }

    /** Everything an evaluator may look at. */
    record Input(String question, String expectedAnswer, ExpectedOutcome expectedOutcome,
                 List<String> expectedFacts, String actualOutcome, String answer) {

        /** For evaluators and tests that only need outcomes and facts. */
        public Input(ExpectedOutcome expectedOutcome, List<String> expectedFacts, String actualOutcome, String answer) {
            this(null, null, expectedOutcome, expectedFacts, actualOutcome, answer);
        }
    }

    /** One evaluator's verdict. Advisory checks are recorded and shown, but do not decide PASSED/FAILED. */
    record Check(String evaluator, boolean passed, double score, String reason, boolean advisory) {

        public Check(String evaluator, boolean passed, double score, String reason) {
            this(evaluator, passed, score, reason, false);
        }

        public static Check pass(String evaluator, String reason) {
            return new Check(evaluator, true, 1.0, reason);
        }

        public static Check fail(String evaluator, double score, String reason) {
            return new Check(evaluator, false, score, reason);
        }

        public static Check advisoryOf(String evaluator, boolean passed, double score, String reason) {
            return new Check(evaluator, passed, score, reason, true);
        }
    }
}