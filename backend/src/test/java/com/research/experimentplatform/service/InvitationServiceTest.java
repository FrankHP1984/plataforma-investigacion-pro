package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.AcceptInvitationRequest;
import com.research.experimentplatform.dto.CreateInvitationRequest;
import com.research.experimentplatform.dto.EnrollmentDTO;
import com.research.experimentplatform.dto.InvitationDTO;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ConflictException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.model.ConsentDocumentVersion;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.AffiliationStatus;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentOrganizationLink;
import com.research.experimentplatform.model.Organization;
import com.research.experimentplatform.model.OrganizationType;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.model.Invitation;
import com.research.experimentplatform.model.InvitationStatus;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.Participant;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.ExperimentOrganizationLinkRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.GroupRepository;
import com.research.experimentplatform.repository.InvitationRepository;
import com.research.experimentplatform.repository.ParticipantRepository;
import com.research.experimentplatform.repository.UserRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import com.research.experimentplatform.validation.InvitationValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InvitationServiceTest {

    @Mock
    private InvitationRepository invitationRepository;
    @Mock
    private ExperimentRepository experimentRepository;
    @Mock
    private GroupRepository groupRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ParticipantRepository participantRepository;
    @Mock
    private EnrollmentRepository enrollmentRepository;
    @Mock
    private EnrollmentService enrollmentService;
    @Mock
    private AllocationService allocationService;
    @Mock
    private OwnershipChecker ownershipChecker;
    @Mock
    private ConsentDocumentService consentDocumentService;
    @Mock
    private ParticipantInvitationMailService mailService;
    @Mock
    private ExperimentOrganizationLinkRepository organizationLinkRepository;

    private InvitationService invitationService;

    private User investigador;
    private User participanteUser;
    private Participant participante;
    private Experiment experimento;

    @BeforeEach
    void setUp() {
        InvitationValidator invitationValidator = new InvitationValidator(invitationRepository);
        invitationService = new InvitationService(invitationRepository, experimentRepository, groupRepository,
                userRepository, participantRepository, enrollmentRepository, enrollmentService,
                allocationService, ownershipChecker, invitationValidator, consentDocumentService, mailService,
                organizationLinkRepository);

        investigador = new User("supa-inv-1", "investigador@test.com", UserRole.RESEARCHER);
        investigador.setId(1L);

        participanteUser = new User("supa-part-1", "participante@test.com", UserRole.PARTICIPANT);
        participanteUser.setId(2L);

        participante = new Participant(participanteUser);
        participante.setId(1L);

        experimento = new Experiment();
        experimento.setId(1L);
        experimento.setTitle("Experimento A");
        experimento.setStatus(ExperimentStatus.ACTIVE);
        experimento.setOwner(investigador);
        experimento.setConsentText("Acepto participar en este estudio.");
    }

    // --- createInvitation ---

    @Test
    void createInvitation_datosCorrectos_creaInvitacion() {
        CreateInvitationRequest request = new CreateInvitationRequest("participante@test.com", null);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experimento));
        when(ownershipChecker.canModify(experimento, "supa-inv-1")).thenReturn(true);
        when(invitationRepository.existsByExperimentIdAndInvitedEmailAndStatus(
                1L, "participante@test.com", InvitationStatus.PENDING)).thenReturn(false);
        when(invitationRepository.save(any(Invitation.class))).thenAnswer(i -> {
            Invitation inv = i.getArgument(0);
            inv.setId(1L);
            return inv;
        });

        InvitationDTO result = invitationService.createInvitation(1L, request, "supa-inv-1");

        assertEquals("participante@test.com", result.getInvitedEmail());
        assertEquals(InvitationStatus.PENDING, result.getStatus());
    }

    @Test
    void createInvitation_noEsElDueno_lanzaForbidden() {
        CreateInvitationRequest request = new CreateInvitationRequest("otro@test.com", null);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experimento));
        when(ownershipChecker.canModify(experimento, "supa-otro")).thenReturn(false);

        // "supa-otro" no es el dueño del experimento
        assertThrows(ForbiddenException.class, () ->
                invitationService.createInvitation(1L, request, "supa-otro"));
    }

    @Test
    void createInvitation_yaExisteInvitacionPendiente_lanzaConflict() {
        CreateInvitationRequest request = new CreateInvitationRequest("participante@test.com", null);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experimento));
        when(ownershipChecker.canModify(experimento, "supa-inv-1")).thenReturn(true);
        when(invitationRepository.existsByExperimentIdAndInvitedEmailAndStatus(
                1L, "participante@test.com", InvitationStatus.PENDING)).thenReturn(true);

        assertThrows(ConflictException.class, () ->
                invitationService.createInvitation(1L, request, "supa-inv-1"));
    }

    @Test
    void createInvitation_experimentoFinalizado_lanzaBadRequest() {
        experimento.setStatus(ExperimentStatus.FINISHED);
        CreateInvitationRequest request = new CreateInvitationRequest("participante@test.com", null);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experimento));
        when(ownershipChecker.canModify(experimento, "supa-inv-1")).thenReturn(true);

        assertThrows(BadRequestException.class, () ->
                invitationService.createInvitation(1L, request, "supa-inv-1"));
    }

    @Test
    void createInvitation_conGrupoFueraDeBetweenSubjects_lanzaBadRequest() {
        experimento.setDesignType(DesignType.WITHIN_SUBJECTS);
        CreateInvitationRequest request = new CreateInvitationRequest("participante@test.com", 7L);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experimento));
        when(ownershipChecker.canModify(experimento, "supa-inv-1")).thenReturn(true);

        assertThrows(BadRequestException.class, () ->
                invitationService.createInvitation(1L, request, "supa-inv-1"));
        verify(allocationService).validateExplicitAssignment(experimento);
    }

    // --- acceptInvitation ---

    @Test
    void acceptInvitation_datosCorrectos_creaInscripcion() {
        Invitation invitacion = new Invitation(experimento, "participante@test.com", null,
                LocalDateTime.now().plusDays(7));
        invitacion.setId(1L);
        invitacion.setStatus(InvitationStatus.PENDING);
        invitacion.setToken("token-valido");

        AcceptInvitationRequest request = new AcceptInvitationRequest(true, null, null, null, null);

        when(invitationRepository.findByToken("token-valido")).thenReturn(Optional.of(invitacion));
        when(userRepository.findBySupabaseId("supa-part-1")).thenReturn(Optional.of(participanteUser));
        when(participantRepository.findByUserId(2L)).thenReturn(Optional.of(participante));
        when(enrollmentRepository.existsByParticipantIdAndExperimentId(1L, 1L)).thenReturn(false);
        when(invitationRepository.save(any(Invitation.class))).thenAnswer(i -> i.getArgument(0));
        when(enrollmentService.createEnrollment(eq(participante), eq(experimento),
                eq(com.research.experimentplatform.model.EnrollmentStatus.ACTIVE), eq(null), eq(true), eq(null)))
                .thenReturn(new EnrollmentDTO());

        EnrollmentDTO result = invitationService.acceptInvitation("token-valido", request, "supa-part-1");

        assertNotNull(result);
        assertEquals(InvitationStatus.ACCEPTED, invitacion.getStatus());
    }

    @Test
    void acceptInvitation_conGrupoExplicito_loConservaEnLaInscripcion() {
        experimento.setDesignType(DesignType.BETWEEN_SUBJECTS);
        Group grupo = new Group("Intervención", "", null, experimento);
        grupo.setId(7L);
        Invitation invitacion = new Invitation(experimento, "participante@test.com", grupo,
                LocalDateTime.now().plusDays(7));
        invitacion.setStatus(InvitationStatus.PENDING);
        invitacion.setToken("token-grupo");
        AcceptInvitationRequest request = new AcceptInvitationRequest(true, null, null, null, null);

        when(invitationRepository.findByToken("token-grupo")).thenReturn(Optional.of(invitacion));
        when(userRepository.findBySupabaseId("supa-part-1")).thenReturn(Optional.of(participanteUser));
        when(participantRepository.findByUserId(2L)).thenReturn(Optional.of(participante));
        when(enrollmentRepository.existsByParticipantIdAndExperimentId(1L, 1L)).thenReturn(false);
        when(enrollmentService.createEnrollment(eq(participante), eq(experimento),
                eq(com.research.experimentplatform.model.EnrollmentStatus.ACTIVE), eq(7L), eq(true), eq(null)))
                .thenReturn(new EnrollmentDTO());
        when(invitationRepository.save(any(Invitation.class))).thenAnswer(i -> i.getArgument(0));

        invitationService.acceptInvitation("token-grupo", request, "supa-part-1");

        verify(enrollmentService).createEnrollment(participante, experimento,
                com.research.experimentplatform.model.EnrollmentStatus.ACTIVE, 7L, true, null);
        assertEquals(InvitationStatus.ACCEPTED, invitacion.getStatus());
    }

    @Test
    void acceptInvitation_sinAceptarContrato_lanzaForbidden() {
        Invitation invitacion = new Invitation(experimento, "participante@test.com", null,
                LocalDateTime.now().plusDays(7));
        invitacion.setStatus(InvitationStatus.PENDING);
        invitacion.setToken("token-valido");

        // consentAgreed = false
        AcceptInvitationRequest request = new AcceptInvitationRequest(false, null, null, null, null);

        when(invitationRepository.findByToken("token-valido")).thenReturn(Optional.of(invitacion));

        assertThrows(ForbiddenException.class, () ->
                invitationService.acceptInvitation("token-valido", request, "supa-part-1"));
    }

    @Test
    void acceptInvitation_emailDistintoAlInvitado_lanzaForbidden() {
        Invitation invitacion = new Invitation(experimento, "participante@test.com", null,
                LocalDateTime.now().plusDays(7));
        invitacion.setStatus(InvitationStatus.PENDING);
        invitacion.setToken("token-valido");

        AcceptInvitationRequest request = new AcceptInvitationRequest(true, null, null, null, null);

        User otroUser = new User("supa-otro", "otro@test.com", UserRole.PARTICIPANT);
        otroUser.setId(99L);

        when(invitationRepository.findByToken("token-valido")).thenReturn(Optional.of(invitacion));
        when(userRepository.findBySupabaseId("supa-otro")).thenReturn(Optional.of(otroUser));

        // "otro@test.com" intenta aceptar una invitación enviada a "participante@test.com"
        assertThrows(ForbiddenException.class, () ->
                invitationService.acceptInvitation("token-valido", request, "supa-otro"));
    }

    @Test
    void acceptInvitation_invitacionExpirada_lanzaBadRequest() {
        Invitation invitacion = new Invitation(experimento, "participante@test.com", null,
                LocalDateTime.now().minusDays(1)); // ya expiró
        invitacion.setStatus(InvitationStatus.PENDING);
        invitacion.setToken("token-expirado");

        AcceptInvitationRequest request = new AcceptInvitationRequest(true, null, null, null, null);

        when(invitationRepository.findByToken("token-expirado")).thenReturn(Optional.of(invitacion));
        when(invitationRepository.save(any(Invitation.class))).thenAnswer(i -> i.getArgument(0));

        assertThrows(BadRequestException.class, () ->
                invitationService.acceptInvitation("token-expirado", request, "supa-part-1"));
    }

    @Test
    void acceptInvitation_invitacionYaAceptada_lanzaConflict() {
        Invitation invitacion = new Invitation(experimento, "participante@test.com", null,
                LocalDateTime.now().plusDays(7));
        invitacion.setStatus(InvitationStatus.ACCEPTED);
        invitacion.setToken("token-usado");

        AcceptInvitationRequest request = new AcceptInvitationRequest(true, null, null, null, null);

        when(invitationRepository.findByToken("token-usado")).thenReturn(Optional.of(invitacion));

        assertThrows(ConflictException.class, () ->
                invitationService.acceptInvitation("token-usado", request, "supa-part-1"));
    }

    // --- declineInvitation ---

    @Test
    void declineInvitation_soloConToken_cambiaEstadoADeclined() {
        Invitation invitacion = new Invitation(experimento, "participante@test.com", null,
                LocalDateTime.now().plusDays(7));
        invitacion.setStatus(InvitationStatus.PENDING);
        invitacion.setToken("token-valido");

        when(invitationRepository.findByToken("token-valido")).thenReturn(Optional.of(invitacion));
        when(invitationRepository.save(any(Invitation.class))).thenAnswer(i -> i.getArgument(0));

        invitationService.declineInvitation("token-valido");

        assertEquals(InvitationStatus.DECLINED, invitacion.getStatus());
    }

    @Test
    void declineInvitation_yaAceptada_lanzaConflict() {
        Invitation invitacion = new Invitation(experimento, "participante@test.com", null,
                LocalDateTime.now().plusDays(7));
        invitacion.setStatus(InvitationStatus.ACCEPTED);
        invitacion.setToken("token-usado");

        when(invitationRepository.findByToken("token-usado")).thenReturn(Optional.of(invitacion));

        assertThrows(ConflictException.class, () -> invitationService.declineInvitation("token-usado"));
        verify(invitationRepository, never()).save(any(Invitation.class));
    }

    // --- envio del correo al crear ---

    @Test
    void createInvitation_enviaCorreoConEnlaceYLoIndicaEnLaRespuesta() {
        investigador.setFirstName("Ana");
        investigador.setLastName("Ruiz");
        experimento.setPublicTitle("Estudio sobre el sueño");
        CreateInvitationRequest request = new CreateInvitationRequest("  participante@test.com ", null);
        prepararCreacion();
        when(mailService.sendParticipantInvitation(eq("participante@test.com"), eq("Ana Ruiz"),
                eq("investigador@test.com"), eq("Estudio sobre el sueño"), any(), any())).thenReturn(true);

        InvitationDTO result = invitationService.createInvitation(1L, request, "supa-inv-1");

        assertEquals("participante@test.com", result.getInvitedEmail());
        assertTrue(result.getEmailSent());
    }

    @Test
    void createInvitation_siFallaElCorreo_laInvitacionSeGuardaIgual() {
        CreateInvitationRequest request = new CreateInvitationRequest("participante@test.com", null);
        prepararCreacion();
        when(mailService.sendParticipantInvitation(any(), any(), any(), any(), any(), any())).thenReturn(false);

        InvitationDTO result = invitationService.createInvitation(1L, request, "supa-inv-1");

        verify(invitationRepository).save(any(Invitation.class));
        assertFalse(result.getEmailSent());
        assertEquals(InvitationStatus.PENDING, result.getStatus());
    }

    // --- vista publica por token ---

    @Test
    void getInvitationByToken_ocultaElGrupoYMuestraElConsentimientoVigente() {
        Group grupo = new Group();
        grupo.setId(7L);
        grupo.setName("Intervención");
        Invitation invitacion = new Invitation(experimento, "participante@test.com", grupo,
                LocalDateTime.now().plusDays(7));
        invitacion.setToken("tok");

        ConsentDocumentVersion version = new ConsentDocumentVersion();
        version.setId(3L);
        version.setVersionNumber(2);
        version.setTitle("Consentimiento v2");
        version.setContent("Texto completo del consentimiento.");
        experimento.setBriefSummary("Resumen para participantes.");

        when(invitationRepository.findByToken("tok")).thenReturn(Optional.of(invitacion));
        when(consentDocumentService.findCurrentVersion(1L)).thenReturn(version);

        InvitationDTO dto = invitationService.getInvitationByToken("tok");

        assertNull(dto.getGroupId());
        assertNull(dto.getGroupName());
        assertEquals(3L, dto.getConsentVersionId());
        assertEquals(2, dto.getConsentVersionNumber());
        assertEquals("Texto completo del consentimiento.", dto.getConsentContent());
        assertEquals("Resumen para participantes.", dto.getStudySummary());
        assertEquals(ExperimentStatus.ACTIVE, dto.getExperimentStatus());
    }

    @Test
    void getInvitationByToken_sinVersionPublicada_usaElTextoDelExperimento() {
        Invitation invitacion = new Invitation(experimento, "participante@test.com", null,
                LocalDateTime.now().plusDays(7));
        invitacion.setToken("tok");
        when(invitationRepository.findByToken("tok")).thenReturn(Optional.of(invitacion));

        InvitationDTO dto = invitationService.getInvitationByToken("tok");

        assertNull(dto.getConsentVersionId());
        assertEquals("Acepto participar en este estudio.", dto.getConsentContent());
    }

    @Test
    void getInvitationByToken_pendienteCaducada_seMuestraComoExpirada() {
        Invitation invitacion = new Invitation(experimento, "participante@test.com", null,
                LocalDateTime.now().minusDays(1));
        invitacion.setStatus(InvitationStatus.PENDING);
        invitacion.setToken("tok");
        when(invitationRepository.findByToken("tok")).thenReturn(Optional.of(invitacion));

        assertEquals(InvitationStatus.EXPIRED, invitationService.getInvitationByToken("tok").getStatus());
    }

    // El sello solo sale de afiliaciones aprobadas en organizaciones verificadas; la institucion
    // que el investigador escribe en su perfil se sigue mostrando, pero como texto declarado.
    @Test
    void getInvitationByToken_incluyeLasEntidadesVerificadasQueRespaldanElEstudio() {
        Invitation invitacion = new Invitation(experimento, "participante@test.com", null,
                LocalDateTime.now().plusDays(7));
        invitacion.setToken("tok");
        investigador.setInstitution("Universidad Inventada");
        Organization ucm = new Organization("Universidad Complutense de Madrid", OrganizationType.UNIVERSITY, "ES", true);
        ucm.setId(50L);
        ucm.setLogoUpdatedAt(LocalDateTime.now());
        ExperimentOrganizationLink aprobada = new ExperimentOrganizationLink(experimento, ucm, investigador);
        aprobada.setStatus(AffiliationStatus.APPROVED);
        when(invitationRepository.findByToken("tok")).thenReturn(Optional.of(invitacion));
        when(organizationLinkRepository.findByExperimentIdAndStatusAndOrganizationVerifiedTrue(
                1L, AffiliationStatus.APPROVED)).thenReturn(List.of(aprobada));

        InvitationDTO dto = invitationService.getInvitationByToken("tok");

        assertEquals(1, dto.getVerifiedOrganizations().size());
        assertEquals(50L, dto.getVerifiedOrganizations().get(0).id());
        assertNotNull(dto.getVerifiedOrganizations().get(0).logoUpdatedAt());
        assertEquals("Universidad Inventada", dto.getResearcherInstitution());
    }

    private void prepararCreacion() {
        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experimento));
        when(ownershipChecker.canModify(experimento, "supa-inv-1")).thenReturn(true);
        when(invitationRepository.existsByExperimentIdAndInvitedEmailAndStatus(
                1L, "participante@test.com", InvitationStatus.PENDING)).thenReturn(false);
        when(invitationRepository.save(any(Invitation.class))).thenAnswer(i -> {
            Invitation inv = i.getArgument(0);
            inv.setId(1L);
            return inv;
        });
    }
}
