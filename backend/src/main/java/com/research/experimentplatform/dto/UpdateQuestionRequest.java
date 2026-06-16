package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.QuestionType;
import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public class UpdateQuestionRequest {

    @NotBlank(message = ValidationMessages.TEXTO_PREGUNTA_OBLIGATORIO)
    @Size(max = 1000, message = ValidationMessages.TEXTO_PREGUNTA_MAX_1000)
    private String text;

    @NotNull(message = ValidationMessages.TIPO_PREGUNTA_OBLIGATORIO)
    private QuestionType type;

    private List<String> options;
    private Integer minValue;
    private Integer maxValue;
    private Boolean required;
    private Integer questionOrder;

    public UpdateQuestionRequest() {
    }

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }

    public QuestionType getType() { return type; }
    public void setType(QuestionType type) { this.type = type; }

    public List<String> getOptions() { return options; }
    public void setOptions(List<String> options) { this.options = options; }

    public Integer getMinValue() { return minValue; }
    public void setMinValue(Integer minValue) { this.minValue = minValue; }

    public Integer getMaxValue() { return maxValue; }
    public void setMaxValue(Integer maxValue) { this.maxValue = maxValue; }

    public Boolean getRequired() { return required; }
    public void setRequired(Boolean required) { this.required = required; }

    public Integer getQuestionOrder() { return questionOrder; }
    public void setQuestionOrder(Integer questionOrder) { this.questionOrder = questionOrder; }

    private Boolean attentionCheck;
    private String expectedAnswer;

    public Boolean getAttentionCheck() { return attentionCheck; }
    public void setAttentionCheck(Boolean attentionCheck) { this.attentionCheck = attentionCheck; }

    public String getExpectedAnswer() { return expectedAnswer; }
    public void setExpectedAnswer(String expectedAnswer) { this.expectedAnswer = expectedAnswer; }
}
