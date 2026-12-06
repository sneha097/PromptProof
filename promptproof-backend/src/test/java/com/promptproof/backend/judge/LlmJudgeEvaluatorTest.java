package com.promptproof.backend.judge;

import com.promptproof.backend.evaluation.Evaluator;
import com.promptproof.backend.evaluation.FactualAccuracyEvaluator;
import com.promptproof.backend.suite.ExpectedOutcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LlmJudgeEvaluatorTest {

    private static final String REFERENCE = "For sick leave longer than 2 consecutive working days.";

    @Mock
    private GeminiJudgeClient client;

    @Mock
    private JudgeTrust trust;

    private LlmJudgeEvaluator evaluator(boolean withKey) {
        return new LlmJudgeEvaluator(client,
                new JudgeProperties(true, withKey ? "test-key" : "", "https://judge.test", "judge-model", Duration.ofSeconds(5)),
                trust);
    }

    private static Evaluator.Input input(String actualOutcome, String answer, String reference) {
        return new Evaluator.Input("When do I need a medical certificate?", reference, ExpectedOutcome.ANSWERED,
                List.of("2 consecutive working days"), actualOutcome, answer);
    }

    @Test
    void appliesOnlyToAnsweredCasesWithAReference_whenConfigured() {
        String answer = "You need one after two consecutive working days of sick leave.";

        assertThat(evaluator(true).appliesTo(input("ANSWERED", answer, REFERENCE))).isTrue();
        assertThat(evaluator(false).appliesTo(input("ANSWERED", answer, REFERENCE))).isFalse();
        assertThat(evaluator(true).appliesTo(input("NO_RELEVANT_CONTEXT", "I can only help with HR policies.", REFERENCE))).isFalse();
        assertThat(evaluator(true).appliesTo(input("ANSWERED", answer, null))).isFalse();
        verifyNoInteractions(client, trust);
    }

    @Test
    void uncalibratedJudge_isAdvisory() {
        when(trust.isDecisive()).thenReturn(false);
        when(client.judge(anyString())).thenReturn(
                new JudgeVerdict(JudgeVerdict.Label.CORRECT, 0.95, "Two days is the same as 2 days."));

        Evaluator.Check check = evaluator(true).evaluate(input("ANSWERED", "After two consecutive working days.", REFERENCE));

        assertThat(check.passed()).isTrue();
        assertThat(check.advisory()).isTrue();
        assertThat(check.reason()).startsWith("CORRECT");
    }

    @Test
    void calibratedJudge_isDecisive_andSupersedesFactMatching() {
        when(trust.isDecisive()).thenReturn(true);
        when(client.judge(anyString())).thenReturn(
                new JudgeVerdict(JudgeVerdict.Label.CORRECT, 0.95, "Two days is the same as 2 days."));

        LlmJudgeEvaluator judge = evaluator(true);
        Evaluator.Check check = judge.evaluate(input("ANSWERED", "After two consecutive working days.", REFERENCE));

        assertThat(check.advisory()).isFalse();
        assertThat(judge.supersedes()).containsExactly(FactualAccuracyEvaluator.NAME);
    }

    @Test
    void partiallyCorrect_isNotAPass_andScoreIsClamped() {
        when(trust.isDecisive()).thenReturn(false);
        when(client.judge(anyString())).thenReturn(
                new JudgeVerdict(JudgeVerdict.Label.PARTIALLY_CORRECT, 1.7, "Mentions sick leave but not the 2-day rule."));

        Evaluator.Check check = evaluator(true).evaluate(input("ANSWERED", "You get 12 sick days.", REFERENCE));

        assertThat(check.passed()).isFalse();
        assertThat(check.score()).isEqualTo(1.0);
    }
}