package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.CollaboratorDTO;
import com.research.experimentplatform.dto.InviteCollaboratorRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.CollaboratorRole;
import com.research.experimentplatform.model.CollaboratorStatus;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentCollaborator;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.repository.ExperimentCollaboratorRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.UserRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import com.research.experimentplatform.validation.ValidationMessages;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// Fase C del plan de "equipos de investigadores y organizaciones": el CRUD de pertenencia al
// equipo de un experimento. Nadie queda vinculado sin haber aceptado expresamente (mismo patron
// que GitHub/OSF), y dos invariantes se sostienen en todo momento:
//
//   1. Un experimento nunca se queda sin investigador principal. El PI no puede abandonar ni ser
//      expulsado: primero tiene que transferir el rol.
//   2. Solo el PI gestiona el equipo (invitar, expulsar, cambiar roles, transferir).
//
// De momento las invitaciones solo son visibles dentro de la aplicacion: el envio de correo real
// es una fase posterior, y anadirlo no obliga a rediseniar nada de esto.
@Service
public class ExperimentCollaboratorService {

    private final ExperimentCollaboratorRepository collaboratorRepository;
    private final ExperimentRepository experimentRepository;
    private final UserRepository userRepository;
    private final OwnershipChecker ownershipChecker;

    public ExperimentCollaboratorService(ExperimentCollaboratorRepository collaboratorRepository,
                                         ExperimentRepository experimentRepository,
                                         UserRepository userRepository,
                                         OwnershipChecker ownershipChecker) {
        this.collaboratorRepository = collaboratorRepository;
        this.experimentRepository = experimentRepository;
        this.userRepository = userRepository;
        this.ownershipChecker = ownershipChecker;
    }

    // --- Lectura ---

    // El equipo lo ve cualquier miembro, incluido el visor: saber con quien colaboras no es una
    // capacidad de escritura.
    public List<CollaboratorDTO> listTeam(Long experimentId, String supabaseId) {
        Experiment experiment = findExperiment(experimentId);
        if (!ownershipChecker.canView(experiment, supabaseId)) {
            throw new ForbiddenException("You don't have permission to view this experiment's team");
        }
        return collaboratorRepository.findByExperimentId(experimentId).stream()
                .filter(c -> c.getStatus() == CollaboratorStatus.ACTIVE
                        || c.getStatus() == CollaboratorStatus.PENDING_INVITE)
                .map(this::toDTO)
                .toList();
    }

    // Bandeja de "Mis invitaciones": las dirigidas al usuario ya registrado mas las que se
    // enviaron a su email antes de que tuviera cuenta.
    public List<CollaboratorDTO> myPendingInvitations(String supabaseId) {
        User me = findUser(supabaseId);

        List<ExperimentCollaborator> pendientes = new ArrayList<>(
                collaboratorRepository.findByUserSupabaseIdAndStatus(supabaseId, CollaboratorStatus.PENDING_INVITE));
        pendientes.addAll(collaboratorRepository.findByInvitedEmailIgnoreCaseAndUserIsNullAndStatus(
                me.getEmail(), CollaboratorStatus.PENDING_INVITE));

        return pendientes.stream().map(this::toDTO).toList();
    }

    // --- Alta (Create) ---

    @Transactional
    public CollaboratorDTO invite(Long experimentId, InviteCollaboratorRequest request, String supabaseId) {
        Experiment experiment = findExperiment(experimentId);
        ownershipChecker.checkPrincipalInvestigator(experiment, supabaseId);

        if (request.role() == CollaboratorRole.PRINCIPAL_INVESTIGATOR) {
            throw new BadRequestException(ValidationMessages.COLABORADOR_ROL_PI_NO_INVITABLE);
        }

        String email = request.email().trim();
        User invitador = findUser(supabaseId);
        if (email.equalsIgnoreCase(invitador.getEmail())) {
            throw new BadRequestException(ValidationMessages.COLABORADOR_NO_PUEDES_INVITARTE);
        }
        if (!collaboratorRepository.findVigenteByExperimentAndEmail(experimentId, email).isEmpty()) {
            throw new BadRequestException(ValidationMessages.COLABORADOR_YA_INVITADO);
        }

        ExperimentCollaborator invitacion = new ExperimentCollaborator();
        invitacion.setExperiment(experiment);
        // Si el email ya tiene cuenta, la invitacion queda ligada al usuario y aparece en su
        // bandeja; si no, queda suelta hasta que esa persona se registre con ese mismo correo.
        userRepository.findByEmail(email).ifPresent(invitacion::setUser);
        invitacion.setInvitedEmail(email);
        invitacion.setRole(request.role());
        invitacion.setStatus(CollaboratorStatus.PENDING_INVITE);
        invitacion.setInvitedBy(invitador);

        return toDTO(collaboratorRepository.save(invitacion));
    }

    // --- Respuesta del invitado ---

    @Transactional
    public CollaboratorDTO accept(Long collaboratorId, String supabaseId) {
        ExperimentCollaborator invitacion = findPendingAddressedTo(collaboratorId, supabaseId);
        // Resuelve el usuario real si la invitacion se habia enviado solo por email.
        invitacion.setUser(findUser(supabaseId));
        invitacion.setStatus(CollaboratorStatus.ACTIVE);
        invitacion.setRespondedAt(LocalDateTime.now());
        return toDTO(collaboratorRepository.save(invitacion));
    }

    @Transactional
    public CollaboratorDTO decline(Long collaboratorId, String supabaseId) {
        ExperimentCollaborator invitacion = findPendingAddressedTo(collaboratorId, supabaseId);
        invitacion.setUser(findUser(supabaseId));
        invitacion.setStatus(CollaboratorStatus.DECLINED);
        invitacion.setRespondedAt(LocalDateTime.now());
        return toDTO(collaboratorRepository.save(invitacion));
    }

    // --- Modificacion (Update) ---

    @Transactional
    public CollaboratorDTO changeRole(Long experimentId, Long collaboratorId, CollaboratorRole nuevoRol,
                                      String supabaseId) {
        Experiment experiment = findExperiment(experimentId);
        ownershipChecker.checkPrincipalInvestigator(experiment, supabaseId);

        ExperimentCollaborator colaborador = findInExperiment(experimentId, collaboratorId);
        if (colaborador.isPrincipalInvestigator() || nuevoRol == CollaboratorRole.PRINCIPAL_INVESTIGATOR) {
            throw new BadRequestException(ValidationMessages.COLABORADOR_PI_NO_CAMBIA_DE_ROL);
        }

        colaborador.setRole(nuevoRol);
        return toDTO(collaboratorRepository.save(colaborador));
    }

    // Transferir el rol de PI: el destinatario pasa a PI y quien lo cede queda como colaborador.
    // Ademas se actualiza Experiment.owner, porque OwnershipChecker sigue reconociendo al owner
    // historico: si no se sincronizara, el PI saliente conservaria sus permisos.
    @Transactional
    public CollaboratorDTO transferPrincipalInvestigator(Long experimentId, Long collaboratorId,
                                                         String supabaseId) {
        Experiment experiment = findExperiment(experimentId);
        ownershipChecker.checkPrincipalInvestigator(experiment, supabaseId);

        ExperimentCollaborator destino = findInExperiment(experimentId, collaboratorId);
        if (destino.getStatus() != CollaboratorStatus.ACTIVE) {
            throw new BadRequestException(ValidationMessages.COLABORADOR_DEBE_ESTAR_ACTIVO);
        }
        if (destino.getUser() != null && supabaseId.equals(destino.getUser().getSupabaseId())) {
            throw new BadRequestException(ValidationMessages.COLABORADOR_TRANSFERENCIA_A_SI_MISMO);
        }

        currentPrincipalInvestigator(experimentId).ifPresent(saliente -> {
            saliente.setRole(CollaboratorRole.COLLABORATOR);
            collaboratorRepository.save(saliente);
        });

        destino.setRole(CollaboratorRole.PRINCIPAL_INVESTIGATOR);
        ExperimentCollaborator nuevoPi = collaboratorRepository.save(destino);

        experiment.setOwner(destino.getUser());
        experimentRepository.save(experiment);

        return toDTO(nuevoPi);
    }

    // --- Baja (Delete) ---

    @Transactional
    public void remove(Long experimentId, Long collaboratorId, String supabaseId) {
        Experiment experiment = findExperiment(experimentId);
        ownershipChecker.checkPrincipalInvestigator(experiment, supabaseId);

        ExperimentCollaborator colaborador = findInExperiment(experimentId, collaboratorId);
        if (colaborador.isPrincipalInvestigator()) {
            throw new BadRequestException(ValidationMessages.COLABORADOR_PI_NO_SE_EXPULSA);
        }

        // No se borra la fila: expulsar revoca el acceso pero conserva el rastro de que esa
        // persona formo parte del equipo, igual que las politicas de custodia de datos exigen.
        colaborador.setStatus(CollaboratorStatus.REMOVED);
        colaborador.setRespondedAt(LocalDateTime.now());
        collaboratorRepository.save(colaborador);
    }

    @Transactional
    public void leave(Long experimentId, String supabaseId) {
        Experiment experiment = findExperiment(experimentId);

        ExperimentCollaborator yo = collaboratorRepository
                .findByExperimentIdAndUserSupabaseId(experimentId, supabaseId)
                .filter(ExperimentCollaborator::isActive)
                .orElseThrow(() -> new ForbiddenException("You are not a member of this experiment's team"));

        // Invariante: un experimento nunca puede quedarse sin investigador principal.
        if (yo.isPrincipalInvestigator() || ownershipChecker.isPrincipalInvestigator(experiment, supabaseId)) {
            throw new BadRequestException(ValidationMessages.COLABORADOR_PI_NO_PUEDE_ABANDONAR);
        }

        yo.setStatus(CollaboratorStatus.LEFT);
        yo.setRespondedAt(LocalDateTime.now());
        collaboratorRepository.save(yo);
    }

    // --- Apoyo ---

    private Optional<ExperimentCollaborator> currentPrincipalInvestigator(Long experimentId) {
        return collaboratorRepository.findByExperimentIdAndStatus(experimentId, CollaboratorStatus.ACTIVE)
                .stream()
                .filter(ExperimentCollaborator::isPrincipalInvestigator)
                .findFirst();
    }

    // Una invitacion solo la puede responder su destinatario: o esta ligada a su usuario, o se
    // envio a su direccion de correo antes de que tuviera cuenta.
    private ExperimentCollaborator findPendingAddressedTo(Long collaboratorId, String supabaseId) {
        ExperimentCollaborator invitacion = collaboratorRepository.findById(collaboratorId)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.COLABORADOR_NO_ENCONTRADO));

        if (invitacion.getStatus() != CollaboratorStatus.PENDING_INVITE) {
            throw new BadRequestException(ValidationMessages.INVITACION_NO_PENDIENTE);
        }

        User me = findUser(supabaseId);
        boolean ligadaAMiUsuario = invitacion.getUser() != null
                && supabaseId.equals(invitacion.getUser().getSupabaseId());
        boolean dirigidaAMiEmail = invitacion.getUser() == null
                && invitacion.getInvitedEmail() != null
                && invitacion.getInvitedEmail().equalsIgnoreCase(me.getEmail());

        if (!ligadaAMiUsuario && !dirigidaAMiEmail) {
            throw new ForbiddenException(ValidationMessages.INVITACION_NO_ES_TUYA);
        }
        return invitacion;
    }

    private ExperimentCollaborator findInExperiment(Long experimentId, Long collaboratorId) {
        ExperimentCollaborator colaborador = collaboratorRepository.findById(collaboratorId)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.COLABORADOR_NO_ENCONTRADO));
        if (!colaborador.getExperiment().getId().equals(experimentId)) {
            throw new BadRequestException(ValidationMessages.COLABORADOR_NO_PERTENECE_AL_EXPERIMENTO);
        }
        return colaborador;
    }

    private Experiment findExperiment(Long experimentId) {
        return experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.EXPERIMENTO_NO_ENCONTRADO));
    }

    private User findUser(String supabaseId) {
        return userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private CollaboratorDTO toDTO(ExperimentCollaborator c) {
        User u = c.getUser();
        String displayName = null;
        if (u != null) {
            String nombre = ((u.getFirstName() != null ? u.getFirstName() : "") + " "
                    + (u.getLastName() != null ? u.getLastName() : "")).trim();
            displayName = nombre.isEmpty() ? u.getEmail() : nombre;
        }
        return new CollaboratorDTO(
                c.getId(),
                c.getExperiment().getId(),
                c.getExperiment().getTitle(),
                u != null ? u.getId() : null,
                u != null ? u.getEmail() : c.getInvitedEmail(),
                displayName,
                c.getRole(),
                c.getStatus(),
                c.getInvitedAt(),
                c.getRespondedAt());
    }
}
