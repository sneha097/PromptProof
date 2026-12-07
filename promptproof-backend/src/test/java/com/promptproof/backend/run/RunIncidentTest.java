package com.promptproof.backend.run;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RunIncidentTest {

    @Test
    void failedRunsAndMajorityErrorRuns_areIncidents() {
        assertThat(RunDtos.RunResponse.isIncident(RunStatus.COMPLETED, 15, 2)).isFalse();   // your baseline
        assertThat(RunDtos.RunResponse.isIncident(RunStatus.COMPLETED, 15, 13)).isTrue();   // the quota run
        assertThat(RunDtos.RunResponse.isIncident(RunStatus.COMPLETED, 15, 15)).isTrue();   // hr-assist-down
        assertThat(RunDtos.RunResponse.isIncident(RunStatus.FAILED, 4, 3)).isTrue();        // stopped early
        assertThat(RunDtos.RunResponse.isIncident(RunStatus.COMPLETED, 0, 0)).isFalse();
    }
}