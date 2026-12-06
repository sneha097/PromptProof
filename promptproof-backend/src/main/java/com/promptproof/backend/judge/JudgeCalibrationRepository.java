package com.promptproof.backend.judge;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JudgeCalibrationRepository extends JpaRepository<JudgeCalibration, UUID> {

    Optional<JudgeCalibration> findFirstByJudgeModelAndPromptVersionOrderByCreatedAtDesc(String judgeModel, String promptVersion);

    List<JudgeCalibration> findTop20ByOrderByCreatedAtDesc();
}