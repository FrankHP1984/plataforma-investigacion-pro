package com.research.experimentplatform.validation;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.QuestionType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class QuestionValidatorTest {

    private final QuestionValidator questionValidator = new QuestionValidator();

    @Test
    void multipleChoice_conMenosDeDosOpciones_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () ->
                questionValidator.validateQuestionTypeConstraints(
                        QuestionType.MULTIPLE_CHOICE, List.of("Solo una"), null, null));
    }

    @Test
    void multipleChoice_sinOpciones_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () ->
                questionValidator.validateQuestionTypeConstraints(
                        QuestionType.MULTIPLE_CHOICE, null, null, null));
    }

    @Test
    void multipleChoice_conDosOpciones_noLanza() {
        assertDoesNotThrow(() ->
                questionValidator.validateQuestionTypeConstraints(
                        QuestionType.MULTIPLE_CHOICE, List.of("A", "B"), null, null));
    }

    @Test
    void scale_sinMinNiMax_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () ->
                questionValidator.validateQuestionTypeConstraints(QuestionType.SCALE, null, null, null));
    }

    @Test
    void scale_conMinYMax_noLanza() {
        assertDoesNotThrow(() ->
                questionValidator.validateQuestionTypeConstraints(QuestionType.SCALE, null, 1, 10));
    }

    @Test
    void text_sinRestricciones_noLanza() {
        assertDoesNotThrow(() ->
                questionValidator.validateQuestionTypeConstraints(QuestionType.TEXT, null, null, null));
    }
}
