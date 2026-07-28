package com.research.experimentplatform.dto;

import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.NotNull;

public class ScaleItemRequest {

    @NotNull(message = ValidationMessages.PREGUNTA_ID_OBLIGATORIO)
    private Long questionId;

    private boolean reversed;

    public ScaleItemRequest() {
    }

    public Long getQuestionId() { return questionId; }
    public void setQuestionId(Long questionId) { this.questionId = questionId; }

    public boolean isReversed() { return reversed; }
    public void setReversed(boolean reversed) { this.reversed = reversed; }
}
