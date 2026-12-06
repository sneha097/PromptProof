package com.promptproof.backend.judge;

import com.promptproof.backend.common.ApiExceptions;
import com.promptproof.backend.judge.CalibrationDtos.CalibrationItemRequest;
import com.promptproof.backend.judge.CalibrationDtos.CalibrationRequest;
import com.promptproof.backend.judge.CalibrationDtos.CalibrationResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CalibrationServiceTest {

    @Mock
    private GeminiJudgeClient client;

    @Mock
    private JudgeCalibrationRepository repository;

    @Mock
    private JudgeTrust judgeTrust;

    private CalibrationService service(boolean withKey) {
        return new CalibrationService(client,
                new JudgeProperties(true, withKey ? "test-key" : "", "https://judge.test", "judge-model", Duration.ofSeconds(5)),
                new JudgeTrustProperties(true, 0.85, Duration.ZERO),
                repository, judgeTrust);
    }

    private static CalibrationRequest request(int size) {
        return new CalibrationRequest(IntStream.rangeClosed(1, size)
                .mapToObj(i -> new CalibrationItemRequest("CAL-00" + i, "Question " + i, "Reference " + i,
                        "Answer " + i, JudgeVerdict.Label.CORRECT))
                .toList());
    }

    @Test
    void calibrate_fullAgreement_isTrusted() {
        when(client.judge(anyString())).thenReturn(new JudgeVerdict(JudgeVerdict.Label.CORRECT, 0.9, "Matches."));
        when(repository.saveAndFlush(any(JudgeCalibration.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CalibrationResponse response = service(true).calibrate(request(5));

        assertThat(response.gradedItems()).isEqualTo(5);
        assertThat(response.passFailAgreement()).isEqualTo(1.0);
        assertThat(response.trusted()).isTrue();
        assertThat(response.promptVersion()).isEqualTo(JudgePrompt.VERSION);
    }

    @Test
    void calibrate_stopsCallingTheJudgeAfterThreeConsecutiveErrors() {
        when(client.judge(anyString())).thenThrow(new JudgeUnavailableException("Judge model returned HTTP 429"));
        when(repository.saveAndFlush(any(JudgeCalibration.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CalibrationResponse response = service(true).calibrate(request(6));

        verify(client, times(3)).judge(anyString());
        assertThat(response.gradedItems()).isZero();
        assertThat(response.trusted()).isFalse();
        assertThat(response.items()).hasSize(6);
        assertThat(response.items().get(5).error()).contains("Skipped");
    }

    @Test
    void calibrate_withoutKey_isRejected() {
        assertThatThrownBy(() -> service(false).calibrate(request(5)))
                .isInstanceOf(ApiExceptions.BusinessRule.class)
                .hasMessageContaining("not configured");
        verifyNoInteractions(client, repository);
    }
}