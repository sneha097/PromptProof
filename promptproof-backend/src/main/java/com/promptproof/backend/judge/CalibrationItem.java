package com.promptproof.backend.judge;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** One labelled example and the judge's verdict on it (a row in judge_calibration_items). */
@Embeddable
public class CalibrationItem {

    @Column(name = "item_key", nullable = false, length = 20)
    private String itemKey;

    @Column(name = "question", nullable = false, columnDefinition = "text")
    private String question;

    @Column(name = "reference_answer", nullable = false, columnDefinition = "text")
    private String referenceAnswer;

    @Column(name = "assistant_answer", nullable = false, columnDefinition = "text")
    private String assistantAnswer;

    @Enumerated(EnumType.STRING)
    @Column(name = "human_label", nullable = false, length = 20)
    private JudgeVerdict.Label humanLabel;

    @Enumerated(EnumType.STRING)
    @Column(name = "judge_label", length = 20)
    private JudgeVerdict.Label judgeLabel;

    @Column(name = "judge_score")
    private Double judgeScore;

    @Column(name = "reasoning", columnDefinition = "text")
    private String reasoning;

    @Column(name = "error", columnDefinition = "text")
    private String error;

    protected CalibrationItem() {
        // required by JPA
    }

    public CalibrationItem(String itemKey, String question, String referenceAnswer, String assistantAnswer,
                           JudgeVerdict.Label humanLabel, JudgeVerdict.Label judgeLabel, Double judgeScore,
                           String reasoning, String error) {
        this.itemKey = itemKey;
        this.question = question;
        this.referenceAnswer = referenceAnswer;
        this.assistantAnswer = assistantAnswer;
        this.humanLabel = humanLabel;
        this.judgeLabel = judgeLabel;
        this.judgeScore = judgeScore;
        this.reasoning = reasoning;
        this.error = error;
    }

    public boolean isGraded() {
        return judgeLabel != null;
    }

    public String getItemKey() { return itemKey; }
    public String getQuestion() { return question; }
    public String getReferenceAnswer() { return referenceAnswer; }
    public String getAssistantAnswer() { return assistantAnswer; }
    public JudgeVerdict.Label getHumanLabel() { return humanLabel; }
    public JudgeVerdict.Label getJudgeLabel() { return judgeLabel; }
    public Double getJudgeScore() { return judgeScore; }
    public String getReasoning() { return reasoning; }
    public String getError() { return error; }
}