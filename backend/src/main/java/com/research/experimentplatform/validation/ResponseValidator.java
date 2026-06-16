package com.research.experimentplatform.validation;

import com.research.experimentplatform.dto.SubmitResponseRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.EnrollmentStatus;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.model.Question;
import com.research.experimentplatform.model.Response;
import com.research.experimentplatform.repository.PhaseRepository;
import com.research.experimentplatform.repository.QuestionRepository;
import com.research.experimentplatform.repository.ResponseRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
public class ResponseValidator {

    private final PhaseRepository phaseRepository;
    private final QuestionRepository questionRepository;
    private final ResponseRepository responseRepository;

    public ResponseValidator(PhaseRepository phaseRepository, QuestionRepository questionRepository,
                              ResponseRepository responseRepository) {
        this.phaseRepository = phaseRepository;
        this.questionRepository = questionRepository;
        this.responseRepository = responseRepository;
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

    // Date-window check only applies to time-gated designs (LONGITUDINAL, BETWEEN_SUBJECTS, CROSS_SECTIONAL).
    // PRETEST_POSTTEST and WITHIN_SUBJECTS are sequenced by completion, not by calendar.
    public void validateTimeWindow(DesignType designType, Phase phase, LocalDateTime now) {
        boolean isTimeGated = designType == DesignType.LONGITUDINAL
                || designType == DesignType.BETWEEN_SUBJECTS
                || designType == DesignType.CROSS_SECTIONAL;
        if (!isTimeGated) return;

        if (phase.getStartDate() != null && phase.getStartDate().isAfter(now)) {
            throw new BadRequestException(ValidationMessages.FASE_NO_HA_EMPEZADO);
        }
        if (phase.getEndDate() != null && phase.getEndDate().isBefore(now)) {
            throw new BadRequestException(ValidationMessages.FASE_YA_TERMINO);
        }
    }

    // En Between-Subjects la fase debe ser común (sin grupo) o del grupo del participante
    public void validateBetweenSubjectsGroup(DesignType designType, Phase phase, Enrollment enrollment) {
        if (designType != DesignType.BETWEEN_SUBJECTS) return;
        if (phase.getGroup() == null) return;

        Long phaseGroupId = phase.getGroup().getId();
        Long participantGroupId = enrollment.getGroup() != null ? enrollment.getGroup().getId() : null;
        if (!phaseGroupId.equals(participantGroupId)) {
            throw new BadRequestException(ValidationMessages.FASE_NO_PERTENECE_AL_GRUPO);
        }
    }

    // En PRETEST_POSTTEST bloqueamos una fase hasta que la anterior esté completamente respondida
    public void validatePretestPosttestSequence(Experiment experiment, Phase phase, Long enrollmentId) {
        if (experiment.getDesignType() != DesignType.PRETEST_POSTTEST) return;

        List<Phase> fases = phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(experiment.getId());

        int indiceFaseActual = -1;
        for (int i = 0; i < fases.size(); i++) {
            if (fases.get(i).getId().equals(phase.getId())) {
                indiceFaseActual = i;
                break;
            }
        }

        if (indiceFaseActual > 0) {
            Phase faseAnterior = fases.get(indiceFaseActual - 1);
            long totalPreguntas = questionRepository.countByPhaseId(faseAnterior.getId());
            long respuestasDadas = responseRepository
                    .findByEnrollmentIdAndPhaseId(enrollmentId, faseAnterior.getId())
                    .size();

            if (respuestasDadas < totalPreguntas) {
                throw new BadRequestException(ValidationMessages.faseAnteriorIncompleta(faseAnterior.getName()));
            }
        }
    }

    // En WITHIN_SUBJECTS bloqueamos cada condición hasta que la anterior esté completamente respondida
    public void validateWithinSubjectsSequence(Enrollment enrollment, Phase phase, Long enrollmentId) {
        if (enrollment.getExperiment().getDesignType() != DesignType.WITHIN_SUBJECTS) return;

        String secuencia = enrollment.getPhaseSequence();
        if (secuencia == null || secuencia.isBlank()) return;

        String[] partes = secuencia.split(",");

        int posicionActual = -1;
        for (int i = 0; i < partes.length; i++) {
            if (partes[i].trim().equals(String.valueOf(phase.getId()))) {
                posicionActual = i;
                break;
            }
        }

        if (posicionActual > 0) {
            Long idFaseAnterior = Long.parseLong(partes[posicionActual - 1].trim());
            long totalPreguntas = questionRepository.countByPhaseId(idFaseAnterior);
            long respuestasDadas = responseRepository
                    .findByEnrollmentIdAndPhaseId(enrollmentId, idFaseAnterior)
                    .size();

            if (respuestasDadas < totalPreguntas) {
                Phase faseAnterior = phaseRepository.findById(idFaseAnterior).orElse(null);
                String nombreAnterior = faseAnterior != null ? faseAnterior.getName() : "la condición anterior";
                throw new BadRequestException(ValidationMessages.condicionAnteriorIncompleta(nombreAnterior));
            }
        }
    }

    // Las respuestas son inmutables: si ya existe rechazamos
    public void validateResponseNotDuplicate(Long enrollmentId, Long questionId) {
        if (responseRepository.findByEnrollmentIdAndQuestionId(enrollmentId, questionId).isPresent()) {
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
