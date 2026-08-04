package com.research.experimentplatform.dto;

import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.NotNull;

public class SubmitResponseRequest {

    @NotNull(message = ValidationMessages.PREGUNTA_ID_OBLIGATORIO)
    private Long questionId;

    private Long studyEventId;

    private String textValue;

    private Integer numericValue;

    private Boolean booleanValue;

    public SubmitResponseRequest() {
    }

    public Long getQuestionId() {
        return questionId;
    }

    public void setQuestionId(Long questionId) {
        this.questionId = questionId;
    }

    public Long getStudyEventId() { return studyEventId; }
    public void setStudyEventId(Long studyEventId) { this.studyEventId = studyEventId; }

    public String getTextValue() {
        return textValue;
    }

    public void setTextValue(String textValue) {
        this.textValue = textValue;
    }

    public Integer getNumericValue() {
        return numericValue;
    }

    public void setNumericValue(Integer numericValue) {
        this.numericValue = numericValue;
    }

    public Boolean getBooleanValue() {
        return booleanValue;
    }

    public void setBooleanValue(Boolean booleanValue) {
        this.booleanValue = booleanValue;
    }
}
