package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.ResponseDTO;
import com.research.experimentplatform.dto.SubmitResponseRequest;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.EnrollmentStatus;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.model.Question;
import com.research.experimentplatform.model.Response;
import com.research.experimentplatform.model.StudyEvent;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.PhaseRepository;
import com.research.experimentplatform.repository.QuestionRepository;
import com.research.experimentplatform.repository.ResponseRepository;
import com.research.experimentplatform.repository.StudyEventRepository;
import com.research.experimentplatform.validation.designtype.DesignTypeRulesRegistry;
import com.research.experimentplatform.validation.ResponseValidator;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.validation.ValidationMessages;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ResponseService {

    private final ResponseRepository responseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final QuestionRepository questionRepository;
    private final PhaseRepository phaseRepository;
    private final ResponseValidator responseValidator;
    private final StudyEventRepository studyEventRepository;
    private final DesignTypeRulesRegistry designTypeRulesRegistry;

    public ResponseService(ResponseRepository responseRepository,
                          EnrollmentRepository enrollmentRepository,
                          QuestionRepository questionRepository,
                          PhaseRepository phaseRepository,
                          ResponseValidator responseValidator,
                          StudyEventRepository studyEventRepository,
                          DesignTypeRulesRegistry designTypeRulesRegistry) {
        this.responseRepository = responseRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.questionRepository = questionRepository;
        this.phaseRepository = phaseRepository;
        this.responseValidator = responseValidator;
        this.studyEventRepository = studyEventRepository;
        this.designTypeRulesRegistry = designTypeRulesRegistry;
    }

    @Transactional
    public ResponseDTO submitResponse(Long enrollmentId, SubmitResponseRequest request) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment not found"));

        responseValidator.validateEnrollmentActive(enrollment.getStatus());

        Question question = questionRepository.findById(request.getQuestionId())
                .orElseThrow(() -> new ResourceNotFoundException("Question not found"));

        Long enrollmentExperimentId = enrollment.getExperiment().getId();
        Long questionExperimentId = question.getPhase().getExperiment().getId();
        responseValidator.validateQuestionBelongsToEnrollmentExperiment(enrollmentExperimentId, questionExperimentId);

        LocalDateTime now = LocalDateTime.now();
        Phase phase = question.getPhase();
        DesignType designType = enrollment.getExperiment().getDesignType();
        StudyEvent studyEvent = resolveStudyEvent(request.getStudyEventId(), designType, phase);

        responseValidator.validateTimeWindow(designType, phase, now);
        responseValidator.validateGroupAccess(designType, phase, enrollment);
        validatePrerequisitesCompleted(enrollmentId, phase, studyEvent);
        responseValidator.validateSequence(enrollment, phase, enrollmentId);
        if (studyEvent != null) {
            designTypeRulesRegistry.get(designType).validateStudyEvent(enrollment, studyEvent, enrollmentId);
            responseValidator.validateResponseNotDuplicate(enrollmentId, request.getQuestionId(), studyEvent.getId());
        } else {
            responseValidator.validateResponseNotDuplicate(enrollmentId, request.getQuestionId());
        }

        Response response = new Response(enrollment, question);
        response.setStudyEvent(studyEvent);

        responseValidator.validateAndSetResponseValue(response, question, request);

        Response savedResponse = responseRepository.save(response);

        // Para CROSS_SECTIONAL: cuando se responden todas las preguntas, completar la inscripción automáticamente
        if (enrollment.getExperiment().getDesignType() == DesignType.CROSS_SECTIONAL) {
            List<Phase> fases = phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(
                    enrollment.getExperiment().getId()
            );

            if (!fases.isEmpty()) {
                Phase fasePrincipal = fases.get(0);
                long totalPreguntas = questionRepository.countByPhaseId(fasePrincipal.getId());
                long respuestasActuales = responseRepository.findByEnrollmentId(enrollmentId).size();

                if (respuestasActuales >= totalPreguntas && enrollment.getStatus() == EnrollmentStatus.ACTIVE) {
                    enrollment.setStatus(EnrollmentStatus.COMPLETED);
                    enrollment.setCompletedAt(LocalDateTime.now());
                    enrollmentRepository.save(enrollment);
                }
            }
        }

        return convertToDTO(savedResponse);
    }

    public List<ResponseDTO> getResponsesByEnrollment(Long enrollmentId) {
        return responseRepository.findByEnrollmentId(enrollmentId).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    public List<ResponseDTO> getResponsesByQuestion(Long questionId) {
        return responseRepository.findByQuestionId(questionId).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    public List<ResponseDTO> getResponsesByEnrollmentAndPhase(Long enrollmentId, Long phaseId) {
        return responseRepository.findByEnrollmentIdAndPhaseId(enrollmentId, phaseId).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    public List<ResponseDTO> getResponsesByExperiment(Long experimentId) {
        return responseRepository.findByExperimentId(experimentId).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public void deleteResponse(Long id) {
        if (!responseRepository.existsById(id)) {
            throw new ResourceNotFoundException("Response not found");
        }
        responseRepository.deleteById(id);
    }

    public ResponseDTO convertToDTO(Response response) {
        return new ResponseDTO(
                response.getId(),
                response.getEnrollment().getId(),
                response.getQuestion().getId(),
                response.getQuestion().getText(),
                response.getStudyEvent() != null ? response.getStudyEvent().getId() : null,
                response.getStudyEvent() != null ? response.getStudyEvent().getWithinLevel().getCode() : null,
                response.getStudyEvent() != null ? response.getStudyEvent().getWithinLevel().getName() : null,
                response.getTextValue(),
                response.getNumericValue(),
                response.getBooleanValue(),
                response.getSubmittedAt()
        );
    }

    private StudyEvent resolveStudyEvent(Long studyEventId, DesignType designType, Phase phase) {
        if (designType == DesignType.MIXED_SUBJECTS) {
            if (studyEventId == null) throw new BadRequestException("studyEventId is required for MIXED_SUBJECTS");
            StudyEvent event = studyEventRepository.findById(studyEventId)
                    .orElseThrow(() -> new ResourceNotFoundException("Study event not found"));
            if (!event.getPhase().getId().equals(phase.getId())) {
                throw new BadRequestException("The question does not belong to the selected study event");
            }
            return event;
        }
        if (studyEventId != null) throw new BadRequestException("studyEventId only applies to MIXED_SUBJECTS");
        return null;
    }

    private void validatePrerequisitesCompleted(Long enrollmentId, Phase phase, StudyEvent currentEvent) {
        for (Phase prerequisite : phase.getPrerequisites()) {
            long required = questionRepository.countByPhaseId(prerequisite.getId());
            long answered;
            if (currentEvent != null) {
                StudyEvent prerequisiteEvent = studyEventRepository.findByPhaseIdAndWithinLevelId(
                                prerequisite.getId(), currentEvent.getWithinLevel().getId())
                        .orElseThrow(() -> new BadRequestException("Missing prerequisite event for this condition"));
                answered = responseRepository.findByEnrollmentIdAndStudyEventId(
                        enrollmentId, prerequisiteEvent.getId()).size();
            } else {
                answered = responseRepository.findByEnrollmentIdAndPhaseId(enrollmentId, prerequisite.getId()).size();
            }
            if (answered < required) {
                throw new BadRequestException(ValidationMessages.faseAnteriorIncompleta(prerequisite.getName()));
            }
        }
    }
}
