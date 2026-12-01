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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RunExecutorTest {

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

    private static CasePlan plan(String key, String question, String... facts) {
        return new CasePlan(UUID.randomUUID(), key, CaseCategory.FACTUAL, question, ExpectedOutcome.ANSWERED, List.of(facts));
    }

    private static ChatReply reply(String answer) {
        return new ChatReply(answer, List.of(),
                new ChatReply.Metadata("gemini-3.1-flash-lite", 900L, 4, 800, 20, "ANSWERED"));
    }

    @Test
    void execute_recordsPassedFailedAndErrorResults_thenCompletes() {
        when(runStore.startRun(runId)).thenReturn(List.of(
                plan("TC-001", "Q1", "24 days"),
                plan("TC-002", "Q2", "10 days", "31 March"),
                plan("TC-003", "Q3", "90 days")));
        when(hrAssistClient.ask("Q1")).thenReturn(reply("You get 24 days of annual leave."));
        when(hrAssistClient.ask("Q2")).thenReturn(reply("You can carry forward up to 10 days."));
        when(hrAssistClient.ask("Q3")).thenThrow(new HrAssistException("HR Assist returned HTTP 503: unavailable"));

        executor.execute(runId);

        ArgumentCaptor<EvalResult> results = ArgumentCaptor.forClass(EvalResult.class);
        verify(runStore, times(3)).saveResult(eq(runId), results.capture());
        List<EvalResult> saved = results.getAllValues();

        assertThat(saved.get(0).getStatus()).isEqualTo(ResultStatus.PASSED);
        assertThat(saved.get(1).getStatus()).isEqualTo(ResultStatus.FAILED);
        assertThat(saved.get(1).getScore()).isEqualTo(0.75); // outcome 1.0 + facts 0.5, averaged
        assertThat(saved.get(1).getChecks()).anySatisfy(check -> assertThat(check.getReason()).contains("31 March"));
        assertThat(saved.get(2).getStatus()).isEqualTo(ResultStatus.ERROR);
        assertThat(saved.get(2).getErrorMessage()).contains("503");

        verify(runStore).completeRun(runId);
        verify(runStore, never()).failRun(eq(runId), anyString());
    }

    @Test
    void execute_staleDataset_failsRunWithoutCallingHrAssist() {
        when(runStore.startRun(runId)).thenThrow(new IllegalStateException(
                "Suite changed from dataset version 16 to 17 while the run was queued; start a new run"));

        executor.execute(runId);

        verify(runStore).failRun(eq(runId), contains("dataset version"));
        verifyNoInteractions(hrAssistClient);
    }
}