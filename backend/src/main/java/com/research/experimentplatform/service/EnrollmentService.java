package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.EnrollParticipantRequest;
import com.research.experimentplatform.dto.EnrollmentDTO;
import com.research.experimentplatform.dto.ConsentAcceptanceDTO;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.EnrollmentStatus;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.ConsentDocumentVersion;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.Participant;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ConflictException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.GroupRepository;
import com.research.experimentplatform.repository.ParticipantRepository;
import com.research.experimentplatform.repository.PhaseRepository;
import com.research.experimentplatform.repository.QuestionRepository;
import com.research.experimentplatform.repository.ResponseRepository;
import com.research.experimentplatform.repository.UserRepository;
import com.research.experimentplatform.validation.EnrollmentValidator;
import com.research.experimentplatform.validation.ValidationMessages;
import com.research.experimentplatform.validation.designtype.DesignTypeRules;
import com.research.experimentplatform.validation.designtype.DesignTypeRulesRegistry;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class EnrollmentService {

    private final EnrollmentRepository enrollmentRepository;
    private final ParticipantRepository participantRepository;
    private final ExperimentRepository experimentRepository;
    private final GroupRepository groupRepository;
    private final UserRepository userRepository;
    private final EnrollmentValidator enrollmentValidator;
    private final DesignTypeRulesRegistry designTypeRulesRegistry;
    private final PhaseRepository phaseRepository;
    private final QuestionRepository questionRepository;
    private final ResponseRepository responseRepository;
    private final AllocationService allocationService;
    private final ConsentDocumentService consentDocumentService;

    public EnrollmentService(EnrollmentRepository enrollmentRepository,
                             ParticipantRepository participantRepository,
                             ExperimentRepository experimentRepository,
                             GroupRepository groupRepository,
                             UserRepository userRepository,
                             EnrollmentValidator enrollmentValidator,
                             DesignTypeRulesRegistry designTypeRulesRegistry,
                             PhaseRepository phaseRepository,
                             QuestionRepository questionRepository,
                             ResponseRepository responseRepository,
                             AllocationService allocationService,
                             ConsentDocumentService consentDocumentService) {
        this.enrollmentRepository = enrollmentRepository;
        this.participantRepository = participantRepository;
        this.experimentRepository = experimentRepository;
        this.groupRepository = groupRepository;
        this.userRepository = userRepository;
        this.enrollmentValidator = enrollmentValidator;
        this.designTypeRulesRegistry = designTypeRulesRegistry;
        this.phaseRepository = phaseRepository;
        this.questionRepository = questionRepository;
        this.responseRepository = responseRepository;
        this.allocationService = allocationService;
        this.consentDocumentService = consentDocumentService;
    }

    @Transactional
    public EnrollmentDTO enrollParticipant(Long participantId, EnrollParticipantRequest request) {
        Participant participant = participantRepository.findById(participantId)
                .orElseThrow(() -> new ResourceNotFoundException("Participant not found"));

        Experiment experiment = experimentRepository.findById(request.getExperimentId())
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));

        if (experiment.getStatus() != ExperimentStatus.ACTIVE) {
            throw new BadRequestException("Experiment is not active");
        }

        if (experiment.getConsentText() != null && !experiment.getConsentText().isBlank()
                && !Boolean.TRUE.equals(request.getConsentAgreed())) {
            throw new ForbiddenException("You must agree to the consent form to participate");
        }

        return createEnrollment(participant, experiment, EnrollmentStatus.ACTIVE,
                request.getGroupId(), request.getConsentAgreed(), request.getConsentVersionId());
    }

    /**
     * Única puerta de creación de inscripciones. El alta directa y las invitaciones pasan por
     * aquí para que la pertenencia a grupos y los efectos del diseño nunca diverjan.
     */
    @Transactional
    public EnrollmentDTO createEnrollment(Participant participant, Experiment experiment,
                                          EnrollmentStatus status, Long requestedGroupId) {
        return createEnrollment(participant, experiment, status, requestedGroupId, null);
    }

    @Transactional
    public EnrollmentDTO createEnrollment(Participant participant, Experiment experiment,
                                          EnrollmentStatus status, Long requestedGroupId,
                                          Boolean consentAgreed) {
        return createEnrollment(participant, experiment, status, requestedGroupId, consentAgreed, null);
    }

    @Transactional
    public EnrollmentDTO createEnrollment(Participant participant, Experiment experiment,
                                          EnrollmentStatus status, Long requestedGroupId,
                                          Boolean consentAgreed, Long consentVersionId) {
        if (enrollmentRepository.existsByParticipantIdAndExperimentId(
                participant.getId(), experiment.getId())) {
            throw new ConflictException("Participant already enrolled in this experiment");
        }

        ConsentDocumentVersion acceptedVersion = consentDocumentService
                .resolveForAcceptance(experiment, consentAgreed, consentVersionId);

        Enrollment enrollment = new Enrollment(participant, experiment, status);
        if (requestedGroupId != null) {
            allocationService.validateExplicitAssignment(experiment);
        }
        applyRequestedGroup(enrollment, requestedGroupId);
        Optional<com.research.experimentplatform.model.AllocationSlot> reservedSlot = Optional.empty();
        if (experiment.getDesignType() == DesignType.BETWEEN_SUBJECTS
                && enrollment.getGroup() == null && status == EnrollmentStatus.ACTIVE) {
            reservedSlot = allocationService.reserveNextSlot(experiment);
            reservedSlot.ifPresent(slot -> enrollment.setGroup(slot.getGroup()));
        }
        boolean pendingUnderLockedPlan = status == EnrollmentStatus.PENDING
                && allocationService.usesLockedPlan(experiment);
        if (experiment.getDesignType() != null && reservedSlot.isEmpty() && !pendingUnderLockedPlan) {
            designTypeRulesRegistry.get(experiment.getDesignType()).onParticipantEnrolled(enrollment);
        }

        try {
            Enrollment saved = enrollmentRepository.save(enrollment);
            reservedSlot.ifPresent(slot -> allocationService.consume(slot, saved));
            if (acceptedVersion != null) {
                consentDocumentService.recordAcceptance(saved, acceptedVersion);
            }
            return toDTO(saved);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("Participant already enrolled in this experiment");
        }
    }

    private void applyRequestedGroup(Enrollment enrollment, Long requestedGroupId) {
        if (requestedGroupId == null) {
            return;
        }
        if (enrollment.getExperiment().getDesignType() == DesignType.FACTORIAL) {
            throw new BadRequestException("Factorial cells are assigned automatically");
        }
        if (enrollment.getExperiment().getDesignType() != DesignType.BETWEEN_SUBJECTS
                && enrollment.getExperiment().getDesignType() != DesignType.MIXED_SUBJECTS
                && enrollment.getExperiment().getDesignType() != DesignType.FACTORIAL) {
            throw new BadRequestException("Groups can only be assigned in between-subject designs");
        }

        Group group = groupRepository.findById(requestedGroupId)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found"));
        if (!group.getExperiment().getId().equals(enrollment.getExperiment().getId())) {
            throw new BadRequestException("Group does not belong to this experiment");
        }
        enrollment.setGroup(group);
    }

    public Page<EnrollmentDTO> getParticipantEnrollments(Long participantId, Pageable pageable) {
        return enrollmentRepository.findByParticipantId(participantId, pageable)
                .map(this::toDTO);
    }

    public Page<EnrollmentDTO> getEnrollmentsByUserId(String supabaseId, Pageable pageable) {
        User user = userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Participant participant = participantRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Participant not found"));
        return enrollmentRepository.findByParticipantId(participant.getId(), pageable)
                .map(this::toDTO);
    }

    public EnrollmentDTO getEnrollmentById(Long enrollmentId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment not found"));
        return toDTO(enrollment);
    }

    public Page<EnrollmentDTO> getExperimentEnrollments(Long experimentId, Pageable pageable) {
        return enrollmentRepository.findByExperimentId(experimentId, pageable)
                .map(this::toDTO);
    }

    @Transactional
    public EnrollmentDTO updateEnrollmentStatus(Long enrollmentId, EnrollmentStatus newStatus) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment not found"));

        enrollmentValidator.validateStatusTransition(enrollment.getStatus(), newStatus);

        enrollment.setStatus(newStatus);

        if (newStatus == EnrollmentStatus.COMPLETED && enrollment.getCompletedAt() == null) {
            enrollment.setCompletedAt(LocalDateTime.now());
        }

        Enrollment updated = enrollmentRepository.save(enrollment);
        return toDTO(updated);
    }

    @Transactional
    public void withdrawEnrollment(Long enrollmentId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment not found"));

        enrollmentValidator.validateStatusTransition(enrollment.getStatus(), EnrollmentStatus.WITHDRAWN);

        enrollment.setStatus(EnrollmentStatus.WITHDRAWN);
        enrollmentRepository.save(enrollment);
    }

    @Transactional
    public void forceDeleteEnrollment(Long enrollmentId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment not found"));
        enrollmentRepository.delete(enrollment);
    }

    @Transactional
    public EnrollmentDTO assignGroup(Long enrollmentId, Long groupId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment not found"));

        if (enrollment.getExperiment().getDesignType() != DesignType.BETWEEN_SUBJECTS
                && enrollment.getExperiment().getDesignType() != DesignType.MIXED_SUBJECTS
                && enrollment.getExperiment().getDesignType() != DesignType.FACTORIAL) {
            throw new BadRequestException("Groups can only be assigned in between-subject designs");
        }

        Group requestedGroup = null;
        if (groupId != null) {
            requestedGroup = groupRepository.findById(groupId)
                    .orElseThrow(() -> new ResourceNotFoundException("Group not found"));
            if (!requestedGroup.getExperiment().getId().equals(enrollment.getExperiment().getId())) {
                throw new BadRequestException("Group does not belong to this experiment");
            }
        }

        Long currentGroupId = enrollment.getGroup() != null ? enrollment.getGroup().getId() : null;
        if (java.util.Objects.equals(currentGroupId, groupId)) {
            return toDTO(enrollment);
        }
        allocationService.validateExplicitAssignment(enrollment.getExperiment());
        if (enrollment.getExperiment().getDesignType() == DesignType.FACTORIAL) {
            throw new ConflictException("Factorial cell assignments are immutable");
        }
        if (enrollment.getStatus() == EnrollmentStatus.COMPLETED
                || enrollment.getStatus() == EnrollmentStatus.WITHDRAWN) {
            throw new BadRequestException("The group cannot be changed after the enrollment has closed");
        }
        if (enrollment.getExperiment().getDesignType() == DesignType.MIXED_SUBJECTS
                && !enrollment.getStudyEventAssignments().isEmpty()) {
            throw new ConflictException("The group cannot be changed after the mixed-design sequence has been assigned");
        }
        if (responseRepository.existsByEnrollmentId(enrollmentId)) {
            throw new ConflictException("The group cannot be changed after participation has started");
        }

        enrollment.setGroup(requestedGroup);
        return toDTO(enrollmentRepository.save(enrollment));
    }

    @Transactional
    public EnrollmentDTO completeEnrollment(Long enrollmentId, String supabaseId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment not found"));

        User user = userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Participant participant = participantRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Participant not found"));

        if (!enrollment.getParticipant().getId().equals(participant.getId())) {
            throw new ForbiddenException("You can only complete your own enrollments");
        }

        enrollmentValidator.validateStatusTransition(enrollment.getStatus(), EnrollmentStatus.COMPLETED);
        validateAllRelevantPhasesAnswered(enrollment);
        enrollment.setStatus(EnrollmentStatus.COMPLETED);
        enrollment.setCompletedAt(LocalDateTime.now());

        return toDTO(enrollmentRepository.save(enrollment));
    }

    // Punto débil identificado: nada comprobaba que el participante hubiera respondido todas
    // las preguntas de las fases que le corresponden antes de poder marcar su inscripción como
    // completada. Un participante podía completar solo una condición/fase de varias y quedar
    // como COMPLETED igualmente. Sin designType no hay reglas que aplicar (compatibilidad con
    // experimentos antiguos sin tipo de diseño asignado).
    private void validateAllRelevantPhasesAnswered(Enrollment enrollment) {
        Experiment experiment = enrollment.getExperiment();
        if (experiment.getDesignType() == null) return;

        List<Phase> allPhases = phaseRepository.findByExperimentId(experiment.getId());
        DesignTypeRules rules = designTypeRulesRegistry.get(experiment.getDesignType());
        rules.validateCompletion(enrollment);
        List<Long> relevantPhaseIds = rules.relevantPhaseIdsForCompletion(enrollment, allPhases);

        for (Long phaseId : relevantPhaseIds) {
            long totalPreguntas = questionRepository.countByPhaseId(phaseId);
            long respuestasDadas = responseRepository.findByEnrollmentIdAndPhaseId(enrollment.getId(), phaseId).size();
            if (respuestasDadas < totalPreguntas) {
                Phase fase = allPhases.stream().filter(p -> p.getId().equals(phaseId)).findFirst().orElse(null);
                String nombreFase = fase != null ? fase.getName() : "una de las fases";
                throw new BadRequestException(ValidationMessages.inscripcionIncompleta(nombreFase));
            }
        }
    }

    public long countActiveEnrollments(Long experimentId) {
        return enrollmentRepository.countByExperimentIdAndStatus(experimentId, EnrollmentStatus.ACTIVE);
    }

    @Transactional
    public ConsentAcceptanceDTO acceptCurrentConsent(Long enrollmentId, boolean consentAgreed,
                                                     Long consentVersionId,
                                                     String supabaseId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment not found"));
        User user = userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Participant participant = participantRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Participant not found"));
        if (!enrollment.getParticipant().getId().equals(participant.getId())) {
            throw new ForbiddenException("You can only accept consent for your own enrollment");
        }
        ConsentDocumentVersion current = consentDocumentService
                .resolveForAcceptance(enrollment.getExperiment(), consentAgreed, consentVersionId);
        if (current == null) {
            throw new BadRequestException("This experiment has no published consent document");
        }
        return consentDocumentService.recordAcceptance(enrollment, current);
    }

    public EnrollmentDTO toDTO(Enrollment enrollment) {
        Long groupId = null;
        String groupName = null;
        if (enrollment.getGroup() != null) {
            groupId = enrollment.getGroup().getId();
            groupName = enrollment.getGroup().getName();
        }

        return new EnrollmentDTO(
                enrollment.getId(),
                enrollment.getParticipant().getId(),
                enrollment.getExperiment().getId(),
                enrollment.getExperiment().getTitle(),
                groupId,
                groupName,
                enrollment.getStatus(),
                enrollment.getEnrolledAt(),
                enrollment.getCompletedAt(),
                enrollment.getPhaseSequence()
        );
    }
}
