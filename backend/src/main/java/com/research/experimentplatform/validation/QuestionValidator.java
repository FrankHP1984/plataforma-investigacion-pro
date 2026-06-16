package com.research.experimentplatform.validation;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.QuestionType;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class QuestionValidator {

    public void validateQuestionTypeConstraints(QuestionType type, List<String> options,
                                                  Integer minValue, Integer maxValue) {
        if (type == QuestionType.MULTIPLE_CHOICE) {
            if (options == null || options.size() < 2) {
                throw new BadRequestException(ValidationMessages.MULTIPLE_CHOICE_MIN_OPCIONES);
            }
        }
        if (type == QuestionType.SCALE) {
            if (minValue == null || maxValue == null) {
                throw new BadRequestException(ValidationMessages.SCALE_REQUIERE_MIN_Y_MAX);
            }
        }
    }
}
