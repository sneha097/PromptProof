package com.promptproof.backend.run;

import com.promptproof.backend.evaluation.EvaluationService;
import com.promptproof.backend.evaluation.FactualAccuracyEvaluator;
import com.promptproof.backend.evaluation.OutcomeEvaluator;
import com.promptproof.backend.hrassist.ChatReply;
import com.promptproof.backend.hrassist.HrAssistClient;
import com.promptproof.backend.hrassist.HrAssistException;
import com.promptproof.backend.suite.CaseCategory;
import com.promptproof.backend.suite.ExpectedOutcome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The early-stop rule: a run stops after MAX_CONSECUTIVE_ERRORS errors in a row, but not for scattered errors. */
@ExtendWith(MockitoExtension.class)
class RunExecutorCircuitBreakerTest {

    @Mock
    private RunStore runStore;

    @Mock
    private HrAssistClient hrAssistClient;

    private RunExecutor executor;
    private final UUID runId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        EvaluationService evaluation = new EvaluationService(List.of(new OutcomeEvaluator(), new FactualAccuracyEvaluator()));
        executor = new RunExecutor(runStore, hrAssistClient, evaluation, new RunProperties(Duration.ZERO, 10));
    }

    private static List<CasePlan> fiveCases() {
        return List.of(1, 2, 3, 4, 5).stream()
                .map(i -> new CasePlan(UUID.randomUUID(), "TC-00" + i, CaseCategory.FACTUAL, "Q" + i,
                        ExpectedOutcome.ANSWERED, List.of("24 days")))
                .toList();
    }

    private static ChatReply answered() {
        return new ChatReply("You get 24 days of annual leave.", List.of(),
                new ChatReply.Metadata("gemini-3.1-flash-lite", 900L, 4, 800, 20, "ANSWERED"));
    }

    private static HrAssistException unavailable() {
        return new HrAssistException("HR Assist returned HTTP 503: AI provider unavailable");
    }

    @Test
    void threeConsecutiveErrors_stopTheRunEarly() {
        when(runStore.startRun(runId)).thenReturn(fiveCases());
        when(hrAssistClient.ask("Q1")).thenReturn(answered());
        when(hrAssistClient.ask("Q2")).thenThrow(unavailable());
        when(hrAssistClient.ask("Q3")).thenThrow(unavailable());
        when(hrAssistClient.ask("Q4")).thenThrow(unavailable());

        executor.execute(runId);

        verify(runStore, times(4)).saveResult(eq(runId), any(EvalResult.class));
        verify(hrAssistClient, never()).ask("Q5");
        verify(runStore).failRun(eq(runId), contains("3 consecutive errors"));
        verify(runStore, never()).completeRun(runId);
    }

    @Test
    void anAnsweredCaseResetsTheCounter() {
        when(runStore.startRun(runId)).thenReturn(fiveCases());
        when(hrAssistClient.ask("Q1")).thenThrow(unavailable());
        when(hrAssistClient.ask("Q2")).thenThrow(unavailable());
        when(hrAssistClient.ask("Q3")).thenReturn(answered());
        when(hrAssistClient.ask("Q4")).thenThrow(unavailable());
        when(hrAssistClient.ask("Q5")).thenThrow(unavailable());

        executor.execute(runId);

        verify(runStore, times(5)).saveResult(eq(runId), any(EvalResult.class));
        verify(runStore).completeRun(runId);
        verify(runStore, never()).failRun(any(), anyString());
    }
}