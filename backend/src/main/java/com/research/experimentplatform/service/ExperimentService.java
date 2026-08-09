package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.CreateExperimentRequest;
import com.research.experimentplatform.dto.ExperimentDTO;
import com.research.experimentplatform.dto.UpdateExperimentRequest;
import com.research.experimentplatform.model.CollaboratorRole;
import com.research.experimentplatform.model.CollaboratorStatus;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.EnrollmentStatus;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentCollaborator;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.ExperimentCollaboratorRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.UserRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import com.research.experimentplatform.validation.ExperimentValidator;
import com.research.experimentplatform.validation.designtype.DesignTypeRulesRegistry;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class ExperimentService {

    private final ExperimentRepository experimentRepository;
    private final UserRepository userRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final ExperimentCollaboratorRepository collaboratorRepository;
    private final OwnershipChecker ownershipChecker;
    private final ExperimentValidator experimentValidator;
    private final DesignTypeRulesRegistry designTypeRulesRegistry;
    private final AllocationService allocationService;
    private final ConsentDocumentService consentDocumentService;

    public ExperimentService(ExperimentRepository experimentRepository,
                             UserRepository userRepository,
                             EnrollmentRepository enrollmentRepository,
                             ExperimentCollaboratorRepository collaboratorRepository,
                             OwnershipChecker ownershipChecker,
                             ExperimentValidator experimentValidator,
                             DesignTypeRulesRegistry designTypeRulesRegistry,
                             AllocationService allocationService,
                             ConsentDocumentService consentDocumentService) {
        this.experimentRepository = experimentRepository;
        this.userRepository = userRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.collaboratorRepository = collaboratorRepository;
        this.ownershipChecker = ownershipChecker;
        this.experimentValidator = experimentValidator;
        this.designTypeRulesRegistry = designTypeRulesRegistry;
        this.allocationService = allocationService;
        this.consentDocumentService = consentDocumentService;
    }

    @Transactional
    public ExperimentDTO createExperiment(CreateExperimentRequest request, String supabaseId) {
        User owner = userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Owner not found"));

        // TESTER puede crear experimentos igual que RESEARCHER: son las cuentas del Banco de
        // Pruebas (ver TestScenarioService), que reproducen el mismo flujo que un investigador
        // real para generar datos sinteticos de testing.
        if (owner.getRole() != UserRole.RESEARCHER && owner.getRole() != UserRole.ADMIN
                && owner.getRole() != UserRole.TESTER) {
            throw new ForbiddenException("Only researchers can create experiments");
        }

        experimentValidator.validateStartDateNotInPast(request.startDate());
        experimentValidator.validateExperimentDates(request.startDate(), request.endDate());

        Experiment experiment = new Experiment();
        experiment.setTitle(request.title());
        experiment.setDescription(request.description());
        experiment.setDesignType(request.designType());
        experiment.setStartDate(request.startDate());
        experiment.setEndDate(request.endDate());
        experiment.setStatus(ExperimentStatus.DRAFT);
        experiment.setOwner(owner);
        experiment.setConsentText(request.consentText());
        experiment.setDebriefingText(request.debriefingText());

        Experiment created = experimentRepository.save(experiment);
        consentDocumentService.syncFromLegacyEditor(created, request.consentText(), supabaseId);

        // El equipo del experimento nace con su creador como investigador principal activo: a
        // partir de la Fase B, "ser el owner" se expresa como "ser el colaborador con rol PI".
        collaboratorRepository.save(new ExperimentCollaborator(
                created, owner, CollaboratorRole.PRINCIPAL_INVESTIGATOR, CollaboratorStatus.ACTIVE));

        return convertToDTO(created);
    }

    public ExperimentDTO getExperiment(Long id) {
        Experiment experiment = experimentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        return convertToDTO(experiment);
    }

    public Page<ExperimentDTO> getAllExperiments(Pageable pageable) {
        return experimentRepository.findAll(pageable)
                .map(this::convertToDTO);
    }

    // Desde la Fase C incluye tambien los experimentos en cuyo equipo participa el investigador
    // como colaborador o visor activo, no solo los que ha creado el mismo.
    public Page<ExperimentDTO> getExperimentsByOwner(String supabaseId, Pageable pageable) {
        userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Owner not found"));
        return experimentRepository.findAccessibleBy(supabaseId, pageable)
                .map(this::convertToDTO);
    }

    @Transactional
    public ExperimentDTO updateExperiment(Long id, UpdateExperimentRequest request, String supabaseId) {
        Experiment experiment = experimentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));

        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to modify this experiment");
        }

        // Activar o finalizar son transiciones sin vuelta atras: por diseno, un colaborador no
        // puede provocar un dano irreversible aunque tenga permiso para editar el resto.
        if (isIrreversibleTransition(request.status())) {
            ownershipChecker.checkPrincipalInvestigator(experiment, supabaseId);
        }

        validateDateChangesAllowedForStatus(experiment, request);
        validateNewDates(experiment, request);
        applyFieldUpdates(experiment, request);
        applyStatusTransition(experiment, request.status());

        Experiment result = experimentRepository.save(experiment);
        consentDocumentService.syncFromLegacyEditor(result, request.consentText(), supabaseId);
        return convertToDTO(result);
    }

    // Las dos transiciones que el plan reserva al investigador principal por ser irreversibles.
    private boolean isIrreversibleTransition(ExperimentStatus newStatus) {
        return newStatus == ExperimentStatus.ACTIVE || newStatus == ExperimentStatus.FINISHED;
    }

    // Algunas fechas se congelan según el estado: un experimento FINISHED no admite cambios de
    // fechas, y uno ACTIVE no admite mover su fecha de inicio (ya empezó). Estas guardas se
    // comprueban antes de validar el contenido de las fechas nuevas.
    private void validateDateChangesAllowedForStatus(Experiment experiment, UpdateExperimentRequest request) {
        if (experiment.getStatus() == ExperimentStatus.FINISHED
                && (request.startDate() != null || request.endDate() != null)) {
            throw new BadRequestException("Cannot change dates of a finished experiment");
        }
        if (experiment.getStatus() == ExperimentStatus.ACTIVE && request.startDate() != null) {
            throw new BadRequestException("Cannot change the start date of an active experiment");
        }
    }

    // Valida el rango resultante de fusionar las fechas entrantes con las ya guardadas (un PATCH
    // puede traer solo una de las dos), incluyendo que las fases existentes sigan dentro del rango.
    private void validateNewDates(Experiment experiment, UpdateExperimentRequest request) {
        LocalDateTime effectiveStart = request.startDate() != null
                ? request.startDate() : experiment.getStartDate();
        LocalDateTime effectiveEnd = request.endDate() != null
                ? request.endDate() : experiment.getEndDate();

        experimentValidator.validateStartDateNotInPast(request.startDate());
        experimentValidator.validateExperimentDates(effectiveStart, effectiveEnd);
        experimentValidator.validatePhasesWithinRange(experiment.getId(), effectiveStart, effectiveEnd);
    }

    // Aplica los campos editables presentes en el request (semántica PATCH: null = no tocar).
    // El estado se trata aparte, en applyStatusTransition, por su lógica de activación asociada.
    private void applyFieldUpdates(Experiment experiment, UpdateExperimentRequest request) {
        if (request.title() != null) {
            experiment.setTitle(request.title());
        }
        if (request.description() != null) {
            experiment.setDescription(request.description());
        }
        if (request.designType() != null && request.designType() != experiment.getDesignType()) {
            experimentValidator.validateStructureEditable(experiment);
            allocationService.validateStructureChange(experiment);
            experiment.setDesignType(request.designType());
        }
        if (request.startDate() != null) {
            experiment.setStartDate(request.startDate());
        }
        if (request.endDate() != null) {
            experiment.setEndDate(request.endDate());
        }
        if (request.consentText() != null) {
            experiment.setConsentText(request.consentText());
        }
        if (request.debriefingText() != null) {
            experiment.setDebriefingText(request.debriefingText());
        }
    }

    private void applyStatusTransition(Experiment experiment, ExperimentStatus newStatus) {
        if (newStatus == null) {
            return;
        }
        experimentValidator.validateStatusTransition(experiment.getStatus(), newStatus);
        if (newStatus == ExperimentStatus.ACTIVE) {
            experimentValidator.validateDesignTypeForActivation(experiment);
            allocationService.validateActivation(experiment);
            activatePendingEnrollments(experiment);
        }
        experiment.setStatus(newStatus);
    }

    // Al activar un experimento, las inscripciones que estaban a la espera (PENDING) pasan a ACTIVE
    // en bloque para que esos participantes puedan empezar a responder.
    private void activatePendingEnrollments(Experiment experiment) {
        List<Enrollment> pending = enrollmentRepository.findByExperimentIdAndStatus(
                experiment.getId(), EnrollmentStatus.PENDING);
        for (Enrollment e : pending) {
            java.util.Optional<com.research.experimentplatform.model.AllocationSlot> reservedSlot =
                    experiment.getDesignType() == com.research.experimentplatform.model.DesignType.BETWEEN_SUBJECTS
                            && e.getGroup() == null
                            ? allocationService.reserveNextSlot(experiment)
                            : java.util.Optional.empty();
            reservedSlot.ifPresent(slot -> e.setGroup(slot.getGroup()));
            if (experiment.getDesignType() != null && reservedSlot.isEmpty()) {
                designTypeRulesRegistry.get(experiment.getDesignType()).onParticipantEnrolled(e);
            }
            e.setStatus(EnrollmentStatus.ACTIVE);
            reservedSlot.ifPresent(slot -> allocationService.consume(slot, e));
        }
        enrollmentRepository.saveAll(pending);
    }

    @Transactional
    public ExperimentDTO finishExperiment(Long id, String supabaseId) {
        Experiment experiment = experimentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));

        // Finalizar es irreversible: responsabilidad ultima del investigador principal.
        ownershipChecker.checkPrincipalInvestigator(experiment, supabaseId);

        if (experiment.getStatus() != ExperimentStatus.ACTIVE) {
            throw new BadRequestException("Only active experiments can be finished");
        }

        experiment.setStatus(ExperimentStatus.FINISHED);
        return convertToDTO(experimentRepository.save(experiment));
    }

    @Transactional
    public void deleteExperiment(Long id, String supabaseId) {
        Experiment experiment = experimentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        // Borrar arrastra en cascada fases, respuestas y participantes: solo el PI puede hacerlo.
        ownershipChecker.checkPrincipalInvestigator(experiment, supabaseId);

        if (experiment.getStatus() == ExperimentStatus.ACTIVE) {
            throw new BadRequestException("Cannot delete an active experiment. Finish it first.");
        }
        experimentRepository.delete(experiment);
    }

    public ExperimentDTO convertToDTO(Experiment experiment) {
        return new ExperimentDTO(
                experiment.getId(),
                experiment.getTitle(),
                experiment.getDescription(),
                experiment.getDesignType(),
                experiment.getStartDate(),
                experiment.getEndDate(),
                experiment.getStatus(),
                experiment.getOwner().getId(),
                experiment.getConsentText(),
                experiment.getDebriefingText()
        );
    }
}
