package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.AcceptInvitationRequest;
import com.research.experimentplatform.dto.CreateInvitationRequest;
import com.research.experimentplatform.dto.EnrollmentDTO;
import com.research.experimentplatform.dto.InvitationDTO;
import com.research.experimentplatform.dto.VerifiedOrganizationDTO;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ConflictException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.ConsentDocumentVersion;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.EnrollmentStatus;
import com.research.experimentplatform.model.AffiliationStatus;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentOrganizationLink;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.Invitation;
import com.research.experimentplatform.model.InvitationStatus;
import com.research.experimentplatform.model.Participant;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.ExperimentOrganizationLinkRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.GroupRepository;
import com.research.experimentplatform.repository.InvitationRepository;
import com.research.experimentplatform.repository.ParticipantRepository;
import com.research.experimentplatform.repository.UserRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import com.research.experimentplatform.validation.InvitationValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class InvitationService {

    private final InvitationRepository invitationRepository;
    private final ExperimentRepository experimentRepository;
    private final GroupRepository groupRepository;
    private final UserRepository userRepository;
    private final ParticipantRepository participantRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final EnrollmentService enrollmentService;
    private final AllocationService allocationService;
    private final OwnershipChecker ownershipChecker;
    private final InvitationValidator invitationValidator;
    private final ConsentDocumentService consentDocumentService;
    private final ParticipantInvitationMailService mailService;
    private final ExperimentOrganizationLinkRepository organizationLinkRepository;

    public InvitationService(InvitationRepository invitationRepository,
                             ExperimentRepository experimentRepository,
                             GroupRepository groupRepository,
                             UserRepository userRepository,
                             ParticipantRepository participantRepository,
                             EnrollmentRepository enrollmentRepository,
                             EnrollmentService enrollmentService,
                             AllocationService allocationService,
                             OwnershipChecker ownershipChecker,
                             InvitationValidator invitationValidator,
                             ConsentDocumentService consentDocumentService,
                             ParticipantInvitationMailService mailService,
                             ExperimentOrganizationLinkRepository organizationLinkRepository) {
        this.invitationRepository = invitationRepository;
        this.experimentRepository = experimentRepository;
        this.groupRepository = groupRepository;
        this.userRepository = userRepository;
        this.participantRepository = participantRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.enrollmentService = enrollmentService;
        this.allocationService = allocationService;
        this.ownershipChecker = ownershipChecker;
        this.invitationValidator = invitationValidator;
        this.consentDocumentService = consentDocumentService;
        this.mailService = mailService;
        this.organizationLinkRepository = organizationLinkRepository;
    }

    @Transactional
    public InvitationDTO createInvitation(Long experimentId, CreateInvitationRequest request, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));

        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to invite participants to this experiment");
        }

        if (experiment.getStatus() == ExperimentStatus.FINISHED) {
            throw new BadRequestException("Cannot invite participants to a finished experiment");
        }

        String email = request.email().trim();

        // Evitamos invitaciones duplicadas pendientes al mismo email
        if (invitationRepository.existsByExperimentIdAndInvitedEmailAndStatus(
                experimentId, email, InvitationStatus.PENDING)) {
            throw new ConflictException("There is already a pending invitation for this email");
        }

        Group group = null;
        if (request.groupId() != null) {
            allocationService.validateExplicitAssignment(experiment);
            if (experiment.getDesignType() == DesignType.FACTORIAL) {
                throw new BadRequestException("Factorial cells are assigned automatically when the invitation is accepted");
            }
            if (experiment.getDesignType() != DesignType.BETWEEN_SUBJECTS
                    && experiment.getDesignType() != DesignType.MIXED_SUBJECTS
                    && experiment.getDesignType() != DesignType.FACTORIAL) {
                throw new BadRequestException("Groups can only be assigned in between-subject experiments");
            }
            group = groupRepository.findById(request.groupId())
                    .orElseThrow(() -> new ResourceNotFoundException("Group not found"));
            if (!group.getExperiment().getId().equals(experimentId)) {
                throw new BadRequestException("Group does not belong to this experiment");
            }
        }

        // Las invitaciones expiran en 7 días por defecto
        Invitation invitation = new Invitation(experiment, email, group,
                LocalDateTime.now().plusDays(7));
        Invitation saved = invitationRepository.save(invitation);

        // Si el correo falla la invitacion sigue siendo valida: el investigador copia el enlace.
        boolean emailSent = mailService.sendParticipantInvitation(
                email, displayNameOf(experiment.getOwner()),
                experiment.getOwner() != null ? experiment.getOwner().getEmail() : null,
                studyTitleOf(experiment),
                saved.getToken(), saved.getExpiresAt());

        InvitationDTO dto = toDTO(saved);
        dto.setEmailSent(emailSent);
        return dto;
    }

    public List<InvitationDTO> getInvitationsByExperiment(Long experimentId, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));

        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to view these invitations");
        }

        return invitationRepository.findByExperimentId(experimentId).stream()
                .map(this::toDTO)
                .toList();
    }

    // Vista publica (sin autenticar) de la invitacion. Se omite el grupo asignado: la persona aun
    // no ha consentido y conocer su brazo antes de empezar romperia el ocultamiento de la asignacion.
    @Transactional(readOnly = true)
    public InvitationDTO getInvitationByToken(String token) {
        Invitation invitation = invitationRepository.findByToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));
        InvitationDTO dto = toDTO(invitation);
        dto.setGroupId(null);
        dto.setGroupName(null);
        return dto;
    }

    @Transactional
    public EnrollmentDTO acceptInvitation(String token, AcceptInvitationRequest request, String supabaseId) {
        Invitation invitation = invitationRepository.findByToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));

        invitationValidator.validateInvitationUsable(invitation);

        if (!request.consentAgreed()) {
            throw new ForbiddenException("You must agree to the consent form to participate");
        }

        // Verificamos que el usuario autenticado sea el invitado
        User user = userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!user.getEmail().equalsIgnoreCase(invitation.getInvitedEmail())) {
            throw new ForbiddenException("This invitation was not sent to your email address");
        }

        Participant participant = participantRepository.findByUserId(user.getId())
                .orElseGet(() -> participantRepository.save(new Participant(user)));

        Experiment experiment = invitation.getExperiment();

        if (experiment.getStatus() == ExperimentStatus.FINISHED) {
            throw new BadRequestException("Experiment is already finished");
        }

        if (enrollmentRepository.existsByParticipantIdAndExperimentId(participant.getId(), experiment.getId())) {
            throw new ConflictException("You are already enrolled in this experiment");
        }

        // Si el experimento aún no ha empezado, la inscripción queda en PENDING
        // y se activará automáticamente cuando el investigador active el experimento.
        // Si ya está activo, la inscripción es ACTIVE directamente.
        EnrollmentStatus enrollmentStatus = experiment.getStatus() == ExperimentStatus.ACTIVE
                ? EnrollmentStatus.ACTIVE
                : EnrollmentStatus.PENDING;

        Long requestedGroupId = invitation.getGroup() != null ? invitation.getGroup().getId() : null;
        EnrollmentDTO enrollment = enrollmentService.createEnrollment(
                participant, experiment, enrollmentStatus, requestedGroupId, request.consentAgreed(),
                request.consentVersionId());

        invitation.setStatus(InvitationStatus.ACCEPTED);
        invitationRepository.save(invitation);

        return enrollment;
    }

    // Rechazar solo requiere el token, igual que verlo: quien lo tiene es quien recibio el correo, y
    // la persona invitada normalmente aun no tiene cuenta. Rechazar no concede ningun acceso.
    @Transactional
    public void declineInvitation(String token) {
        Invitation invitation = invitationRepository.findByToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));

        invitationValidator.validateInvitationUsable(invitation);

        invitation.setStatus(InvitationStatus.DECLINED);
        invitationRepository.save(invitation);
    }

    public InvitationDTO toDTO(Invitation invitation) {
        Experiment experiment = invitation.getExperiment();
        ConsentDocumentVersion consentVersion = consentDocumentService.findCurrentVersion(experiment.getId());
        User owner = experiment.getOwner();

        InvitationDTO dto = new InvitationDTO();
        dto.setId(invitation.getId());
        dto.setExperimentId(experiment.getId());
        dto.setExperimentTitle(experiment.getTitle());
        dto.setConsentText(experiment.getConsentText());
        dto.setInvitedEmail(invitation.getInvitedEmail());
        dto.setGroupId(invitation.getGroup() != null ? invitation.getGroup().getId() : null);
        dto.setGroupName(invitation.getGroup() != null ? invitation.getGroup().getName() : null);
        dto.setToken(invitation.getToken());
        dto.setStatus(effectiveStatus(invitation));
        dto.setCreatedAt(invitation.getCreatedAt());
        dto.setExpiresAt(invitation.getExpiresAt());

        dto.setStudySummary(studySummaryOf(experiment));
        dto.setResearcherName(displayNameOf(owner));
        dto.setResearcherInstitution(owner != null ? owner.getInstitution() : null);
        dto.setVerifiedOrganizations(verifiedOrganizationsOf(experiment));
        dto.setExperimentStatus(experiment.getStatus());
        dto.setExperimentStartDate(experiment.getStartDate());
        dto.setExperimentEndDate(experiment.getEndDate());

        // El texto que la persona lee debe ser exactamente la version que se registrara como aceptada.
        if (consentVersion != null) {
            dto.setConsentVersionId(consentVersion.getId());
            dto.setConsentContentSha256(consentVersion.getContentSha256());
            dto.setConsentTitle(consentVersion.getTitle());
            dto.setConsentContent(consentVersion.getContent());
            dto.setConsentVersionNumber(consentVersion.getVersionNumber());
        } else {
            dto.setConsentContent(experiment.getConsentText());
        }
        return dto;
    }

    // El sello "Entidad verificada": solo afiliaciones aprobadas por un representante autorizado
    // por Epistelaris, en organizaciones verificadas. El texto libre del perfil no cuenta.
    private List<VerifiedOrganizationDTO> verifiedOrganizationsOf(Experiment experiment) {
        return organizationLinkRepository
                .findByExperimentIdAndStatusAndOrganizationVerifiedTrue(experiment.getId(), AffiliationStatus.APPROVED)
                .stream()
                .map(ExperimentOrganizationLink::getOrganization)
                .map(org -> new VerifiedOrganizationDTO(org.getId(), org.getName(), org.getWebsite(),
                        org.getLogoUpdatedAt()))
                .toList();
    }

    // Una invitacion PENDING cuya fecha ya paso se muestra como EXPIRED sin esperar a que alguien
    // intente usarla (que es cuando InvitationValidator la marca en base de datos).
    private InvitationStatus effectiveStatus(Invitation invitation) {
        if (invitation.getStatus() == InvitationStatus.PENDING
                && invitation.getExpiresAt() != null
                && LocalDateTime.now().isAfter(invitation.getExpiresAt())) {
            return InvitationStatus.EXPIRED;
        }
        return invitation.getStatus();
    }

    private static String studyTitleOf(Experiment experiment) {
        return firstNonBlank(experiment.getPublicTitle(), experiment.getTitle());
    }

    private static String studySummaryOf(Experiment experiment) {
        return firstNonBlank(experiment.getBriefSummary(), experiment.getDescription());
    }

    private static String displayNameOf(User user) {
        if (user == null) return null;
        String nombre = ((user.getFirstName() != null ? user.getFirstName() : "") + " "
                + (user.getLastName() != null ? user.getLastName() : "")).trim();
        return nombre.isEmpty() ? null : nombre;
    }

    private static String firstNonBlank(String a, String b) {
        return a != null && !a.isBlank() ? a : b;
    }
}
