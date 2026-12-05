package com.promptproof.backend.comparison;

import com.promptproof.backend.common.ApiExceptions;
import com.promptproof.backend.comparison.ComparisonDtos.ComparisonResponse;
import com.promptproof.backend.run.EvalRun;
import com.promptproof.backend.run.EvalRunRepository;
import com.promptproof.backend.run.RunDtos.RunResponse;
import com.promptproof.backend.run.RunStatus;
import com.promptproof.backend.run.RunStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ComparisonServiceTest {

    @Mock
    private RunStore runStore;

    @Mock
    private EvalRunRepository runRepository;

    @InjectMocks
    private ComparisonService service;

    private final UUID suiteId = UUID.randomUUID();
    private final Instant now = Instant.now();

    private RunResponse run(UUID id, UUID suite, RunStatus status, int datasetVersion, Double passRate) {
        return new RunResponse(id, suite, "HR Policy Regression", datasetVersion, null, "http://localhost:8081",
                status, 15, 15, 12, 3, 0, passRate, null, now, now, now, 1000L);
    }

    @Test
    void compare_withoutBaseline_usesPreviousCompletedRun() {
        UUID currentId = UUID.randomUUID();
        UUID previousId = UUID.randomUUID();
        EvalRun previous = mock(EvalRun.class);
        when(previous.getId()).thenReturn(previousId);
        when(runStore.getRun(currentId)).thenReturn(run(currentId, suiteId, RunStatus.COMPLETED, 17, 80.0));
        when(runStore.getRun(previousId)).thenReturn(run(previousId, suiteId, RunStatus.COMPLETED, 16, 93.3));
        when(runRepository.findFirstBySuiteIdAndStatusAndCreatedAtBeforeOrderByCreatedAtDesc(suiteId, RunStatus.COMPLETED, now))
                .thenReturn(Optional.of(previous));
        when(runStore.getResults(previousId)).thenReturn(List.of());
        when(runStore.getResults(currentId)).thenReturn(List.of());

        ComparisonResponse response = service.compare(currentId, null);

        assertThat(response.baseline().id()).isEqualTo(previousId);
        assertThat(response.passRateDelta()).isEqualTo(-13.3);
        assertThat(response.datasetChanged()).isTrue();
        assertThat(response.counts()).containsKeys(ChangeType.values());
    }

    @Test
    void compare_runsFromDifferentSuites_isRejected() {
        UUID currentId = UUID.randomUUID();
        UUID otherId = UUID.randomUUID();
        when(runStore.getRun(currentId)).thenReturn(run(currentId, suiteId, RunStatus.COMPLETED, 16, 80.0));
        when(runStore.getRun(otherId)).thenReturn(run(otherId, UUID.randomUUID(), RunStatus.COMPLETED, 3, 90.0));

        assertThatThrownBy(() -> service.compare(currentId, otherId))
                .isInstanceOf(ApiExceptions.BusinessRule.class)
                .hasMessageContaining("different suites");
    }

    @Test
    void compare_runStillRunning_isRejected() {
        UUID currentId = UUID.randomUUID();
        when(runStore.getRun(currentId)).thenReturn(run(currentId, suiteId, RunStatus.RUNNING, 16, null));

        assertThatThrownBy(() -> service.compare(currentId, null))
                .isInstanceOf(ApiExceptions.BusinessRule.class)
                .hasMessageContaining("still RUNNING");
        verifyNoInteractions(runRepository);
    }
}