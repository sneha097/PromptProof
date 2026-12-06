package com.promptproof.backend.judge;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class CalibrationDtos {

    private CalibrationDtos() {
    }

    public record CalibrationItemRequest(
            @NotBlank(message = "key must not be blank") @Size(max = 20) String key,
            @NotBlank(message = "question must not be blank") @Size(max = 1000) String question,
            @NotBlank(message = "referenceAnswer must not be blank") @Size(max = 4000) String referenceAnswer,
            @NotBlank(message = "assistantAnswer must not be blank") @Size(max = 4000) String assistantAnswer,
            @NotNull(message = "humanLabel is required") JudgeVerdict.Label humanLabel
    ) {}

    public record CalibrationRequest(
            @NotNull(message = "items are required")
            @Size(min = 5, max = 50, message = "a calibration needs between 5 and 50 items")
            List<@Valid CalibrationItemRequest> items
    ) {}

    public record CalibrationItemResponse(
            String key,
            String question,
            String referenceAnswer,
            String assistantAnswer,
            JudgeVerdict.Label humanLabel,
            JudgeVerdict.Label judgeLabel,
            Double judgeScore,
            String reasoning,
            String error,
            boolean exactMatch,
            boolean passFailMatch
    ) {
        static CalibrationItemResponse from(CalibrationItem item) {
            boolean graded = item.isGraded();
            boolean humanPass = item.getHumanLabel() == JudgeVerdict.Label.CORRECT;
            boolean judgePass = item.getJudgeLabel() == JudgeVerdict.Label.CORRECT;
            return new CalibrationItemResponse(item.getItemKey(), item.getQuestion(), item.getReferenceAnswer(),
                    item.getAssistantAnswer(), item.getHumanLabel(), item.getJudgeLabel(), item.getJudgeScore(),
                    item.getReasoning(), item.getError(),
                    graded && item.getJudgeLabel() == item.getHumanLabel(),
                    graded && humanPass == judgePass);
        }
    }

    public record CalibrationResponse(
            UUID id,
            String judgeModel,
            String promptVersion,
            int totalItems,
            int gradedItems,
            Double exactAgreement,
            Double passFailAgreement,
            int falsePasses,
            int falseFails,
            double minAgreement,
            boolean trusted,
            Map<String, Map<String, Long>> confusion,
            List<CalibrationItemResponse> items,
            Instant createdAt
    ) {
        static CalibrationResponse from(JudgeCalibration calibration) {
            return new CalibrationResponse(calibration.getId(), calibration.getJudgeModel(),
                    calibration.getPromptVersion(), calibration.getTotalItems(), calibration.getGradedItems(),
                    calibration.getExactAgreement(), calibration.getPassFailAgreement(), calibration.getFalsePasses(),
                    calibration.getFalseFails(), calibration.getMinAgreement(), calibration.isTrusted(),
                    CalibrationMetrics.confusion(calibration.getItems()),
                    calibration.getItems().stream().map(CalibrationItemResponse::from).toList(),
                    calibration.getCreatedAt());
        }
    }

    public record CalibrationSummary(UUID id, Double passFailAgreement, Double exactAgreement,
                                     int gradedItems, int totalItems, boolean trusted, Instant createdAt) {
        static CalibrationSummary from(JudgeCalibration calibration) {
            return new CalibrationSummary(calibration.getId(), calibration.getPassFailAgreement(),
                    calibration.getExactAgreement(), calibration.getGradedItems(), calibration.getTotalItems(),
                    calibration.isTrusted(), calibration.getCreatedAt());
        }
    }

    /** decisiveRequested is the config switch; decisive is what actually applies right now. */
    public record JudgeStatusResponse(boolean configured, String model, String promptVersion,
                                      boolean decisiveRequested, boolean decisive, double minAgreement,
                                      CalibrationSummary latestCalibration) {
    }
}