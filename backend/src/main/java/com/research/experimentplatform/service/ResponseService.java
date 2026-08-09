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
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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

        completarSiHaRespondidoTodo(enrollment);

        return convertToDTO(savedResponse);
    }

    // Cuando un participante ya ha respondido todo lo que le corresponde, su inscripcion pasa a
    // COMPLETED sola. Esto valia solo para CROSS_SECTIONAL, de modo que en pretest-postest,
    // longitudinal, entre-sujetos, etc. una inscripcion seguia ACTIVE para siempre por mucho que el
    // participante hubiera contestado hasta la ultima pregunta: el panel mostraba 0% de finalizacion
    // junto a un 100% de respuestas. Solo se completaba a mano, via completeEnrollment.
    //
    // "Todo lo que le corresponde" es cada par (pregunta, ocurrencia) de las fases que le aplican:
    // las fases comunes mas las de su propio grupo (una fase con group != null es exclusiva de ese
    // grupo). La ocurrencia es el StudyEvent, porque en un diseno mixto una misma pregunta se
    // responde una vez por nivel del factor intra-sujeto; si solo se mirase el id de pregunta, la
    // inscripcion se daria por completa en la primera ronda y las siguientes respuestas chocarian
    // con validateEnrollmentActive. Cuando la fase no tiene StudyEvents, la ocurrencia es unica.
    //
    // Se exigen todas las preguntas, no solo las marcadas como obligatorias: es el criterio que ya
    // usaba CROSS_SECTIONAL, y cerrar la inscripcion en cuanto estan cubiertas las obligatorias
    // impediria enviar las opcionales que faltasen.
    private void completarSiHaRespondidoTodo(Enrollment enrollment) {
        if (enrollment.getStatus() != EnrollmentStatus.ACTIVE) {
            return;
        }

        Long grupoId = enrollment.getGroup() != null ? enrollment.getGroup().getId() : null;
        List<Phase> fasesAplicables = phaseRepository
                .findByExperimentIdOrderByPhaseOrderAsc(enrollment.getExperiment().getId()).stream()
                .filter(fase -> fase.getGroup() == null
                        || (grupoId != null && grupoId.equals(fase.getGroup().getId())))
                .toList();
        if (fasesAplicables.isEmpty()) {
            return;
        }

        Set<List<Long>> exigidas = new HashSet<>();
        for (Phase fase : fasesAplicables) {
            List<Question> preguntas = questionRepository.findByPhaseId(fase.getId());
            List<StudyEvent> eventos = studyEventRepository.findByPhaseIdOrderByEventOrderAsc(fase.getId());
            for (Question pregunta : preguntas) {
                if (eventos.isEmpty()) {
                    exigidas.add(Arrays.asList(pregunta.getId(), null));
                } else {
                    for (StudyEvent evento : eventos) {
                        exigidas.add(Arrays.asList(pregunta.getId(), evento.getId()));
                    }
                }
            }
        }
        if (exigidas.isEmpty()) {
            return;
        }

        Set<List<Long>> respondidas = responseRepository.findByEnrollmentId(enrollment.getId()).stream()
                .map(respuesta -> Arrays.asList(respuesta.getQuestion().getId(),
                        respuesta.getStudyEvent() != null ? respuesta.getStudyEvent().getId() : null))
                .collect(Collectors.toSet());

        if (respondidas.containsAll(exigidas)) {
            enrollment.setStatus(EnrollmentStatus.COMPLETED);
            enrollment.setCompletedAt(LocalDateTime.now());
            enrollmentRepository.save(enrollment);
        }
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
