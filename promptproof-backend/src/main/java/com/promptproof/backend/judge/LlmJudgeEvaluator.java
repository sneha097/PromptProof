package com.promptproof.backend.judge;

import com.promptproof.backend.evaluation.Evaluator;
import com.promptproof.backend.evaluation.FactualAccuracyEvaluator;
import com.promptproof.backend.suite.ExpectedOutcome;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Semantic grading by a model. Advisory by default; decisive only when JudgeTrust says the current
 * model + prompt version passed calibration. When decisive, it supersedes the literal fact matcher.
 */
@Component
@Order(3)
public class LlmJudgeEvaluator implements Evaluator {

    public static final String NAME = "llm_judge";

    private final GeminiJudgeClient client;
    private final JudgeProperties properties;
    private final JudgeTrust trust;

    public LlmJudgeEvaluator(GeminiJudgeClient client, JudgeProperties properties, JudgeTrust trust) {
        this.client = client;
        this.properties = properties;
        this.trust = trust;
    }

    @Override
    public String name() {
        return NAME;
    }

    /** Only answered cases with a human reference answer can be graded semantically. */
    @Override
    public boolean appliesTo(Input input) {
        return properties.isConfigured()
                && input.expectedOutcome() == ExpectedOutcome.ANSWERED
                && "ANSWERED".equals(input.actualOutcome())
                && hasText(input.answer())
                && hasText(input.expectedAnswer());
    }

    @Override
    public Check evaluate(Input input) {
        JudgeVerdict verdict = client.judge(JudgePrompt.build(input.question(), input.expectedAnswer(), input.answer()));
        double score = Math.max(0.0, Math.min(1.0, verdict.score()));
        boolean passed = verdict.verdict() == JudgeVerdict.Label.CORRECT;
        boolean decisive = trust.isDecisive();
        return new Check(NAME, passed, score, verdict.verdict() + ": " + verdict.reasoning(), !decisive);
    }

    /** A calibrated semantic judge replaces literal fact matching ("two days" vs "2 days"). */
    @Override
    public Set<String> supersedes() {
        return Set.of(FactualAccuracyEvaluator.NAME);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}