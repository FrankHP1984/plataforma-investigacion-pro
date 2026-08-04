package com.research.experimentplatform.validation;

import com.research.experimentplatform.dto.SubmitResponseRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.EnrollmentStatus;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.model.Question;
import com.research.experimentplatform.model.Response;
import com.research.experimentplatform.repository.ResponseRepository;
import com.research.experimentplatform.validation.designtype.DesignTypeRulesRegistry;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class ResponseValidator {

    private final ResponseRepository responseRepository;
    private final DesignTypeRulesRegistry designTypeRulesRegistry;

    public ResponseValidator(ResponseRepository responseRepository, DesignTypeRulesRegistry designTypeRulesRegistry) {
        this.responseRepository = responseRepository;
        this.designTypeRulesRegistry = designTypeRulesRegistry;
    }

    public void validateEnrollmentActive(EnrollmentStatus status) {
        if (status != EnrollmentStatus.ACTIVE) {
            throw new BadRequestException(ValidationMessages.ENROLLMENT_NO_ACTIVO);
        }
    }

    public void validateQuestionBelongsToEnrollmentExperiment(Long enrollmentExperimentId, Long questionExperimentId) {
        if (!enrollmentExperimentId.equals(questionExperimentId)) {
            throw new BadRequestException(ValidationMessages.PREGUNTA_NO_PERTENECE_AL_EXPERIMENTO);
        }
    }

    // El control de ventana de fechas, el acceso por grupo y el bloqueo secuencial dependen del
    // DesignType: delegado en DesignTypeRulesRegistry (ver validation/designtype/).
    public void validateTimeWindow(DesignType designType, Phase phase, LocalDateTime now) {
        if (designType == null || !designTypeRulesRegistry.get(designType).isTimeGated()) return;

        if (phase.getStartDate() != null && phase.getStartDate().isAfter(now)) {
            throw new BadRequestException(ValidationMessages.FASE_NO_HA_EMPEZADO);
        }
        if (phase.getEndDate() != null && phase.getEndDate().isBefore(now)) {
            throw new BadRequestException(ValidationMessages.FASE_YA_TERMINO);
        }
    }

    public void validateGroupAccess(DesignType designType, Phase phase, Enrollment enrollment) {
        if (designType == null) return;
        designTypeRulesRegistry.get(designType).validateGroupAccess(phase, enrollment);
    }

    // Bloqueo secuencial: no se puede acceder a una fase sin haber completado la anterior
    // (PRETEST_POSTTEST por orden de fases, WITHIN_SUBJECTS por la secuencia contrabalanceada).
    public void validateSequence(Enrollment enrollment, Phase phase, Long enrollmentId) {
        DesignType designType = enrollment.getExperiment().getDesignType();
        if (designType == null) return;
        designTypeRulesRegistry.get(designType).validateSequence(enrollment, phase, enrollmentId);
    }

    // Las respuestas son inmutables: si ya existe rechazamos
    public void validateResponseNotDuplicate(Long enrollmentId, Long questionId) {
        if (responseRepository.findByEnrollmentIdAndQuestionId(enrollmentId, questionId).isPresent()) {
            throw new BadRequestException(ValidationMessages.RESPUESTA_YA_ENVIADA);
        }
    }

    public void validateResponseNotDuplicate(Long enrollmentId, Long questionId, Long studyEventId) {
        if (responseRepository.findByEnrollmentIdAndQuestionIdAndStudyEventId(
                enrollmentId, questionId, studyEventId).isPresent()) {
            throw new BadRequestException(ValidationMessages.RESPUESTA_YA_ENVIADA);
        }
    }

    public void validateAndSetResponseValue(Response response, Question question, SubmitResponseRequest request) {
        switch (question.getType()) {
            case TEXT:
                if (request.getTextValue() == null && question.getRequired()) {
                    throw new BadRequestException(ValidationMessages.TEXTO_REQUERIDO);
                }
                response.setTextValue(request.getTextValue());
                break;

            case MULTIPLE_CHOICE:
                if (request.getTextValue() == null && question.getRequired()) {
                    throw new BadRequestException(ValidationMessages.OPCION_REQUERIDA);
                }
                if (request.getTextValue() != null && question.getOptions() != null
                        && !question.getOptions().contains(request.getTextValue())) {
                    throw new BadRequestException(
                            ValidationMessages.opcionInvalida(request.getTextValue(), String.join(", ", question.getOptions())));
                }
                response.setTextValue(request.getTextValue());
                break;

            case NUMBER:
            case SCALE:
                if (request.getNumericValue() == null && question.getRequired()) {
                    throw new BadRequestException(ValidationMessages.VALOR_NUMERICO_REQUERIDO);
                }
                if (request.getNumericValue() != null) {
                    if (question.getMinValue() != null && request.getNumericValue() < question.getMinValue()) {
                        throw new BadRequestException(ValidationMessages.valorPorDebajoDelMinimo(question.getMinValue()));
                    }
                    if (question.getMaxValue() != null && request.getNumericValue() > question.getMaxValue()) {
                        throw new BadRequestException(ValidationMessages.valorPorEncimaDelMaximo(question.getMaxValue()));
                    }
                }
                response.setNumericValue(request.getNumericValue());
                break;

            case BOOLEAN:
                if (request.getBooleanValue() == null && question.getRequired()) {
                    throw new BadRequestException(ValidationMessages.VALOR_BOOLEANO_REQUERIDO);
                }
                response.setBooleanValue(request.getBooleanValue());
                break;
        }
    }
}
