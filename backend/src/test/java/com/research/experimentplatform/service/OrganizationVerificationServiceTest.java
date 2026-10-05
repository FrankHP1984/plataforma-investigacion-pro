package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.CreateVerificationRequest;
import com.research.experimentplatform.dto.VerificationRequestDTO;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.model.AffiliationStatus;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentAuditAction;
import com.research.experimentplatform.model.ExperimentOrganizationLink;
import com.research.experimentplatform.model.Organization;
import com.research.experimentplatform.model.OrganizationAdmin;
import com.research.experimentplatform.model.OrganizationAdminStatus;
import com.research.experimentplatform.model.OrganizationType;
import com.research.experimentplatform.model.OrganizationVerificationRequest;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.model.VerificationRequestStatus;
import com.research.experimentplatform.repository.ExperimentOrganizationLinkRepository;
import com.research.experimentplatform.repository.OrganizationAdminRepository;
import com.research.experimentplatform.repository.OrganizationRepository;
import com.research.experimentplatform.repository.OrganizationVerificationDocumentRepository;
import com.research.experimentplatform.repository.OrganizationVerificationRequestRepository;
import com.research.experimentplatform.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Verificacion de entidades. Lo que importa proteger: que nadie llegue a representante (y por
// tanto a poner el sello y el logo) sin correo institucional confirmado, documento firmado y la
// aprobacion manual de un ADMIN de Epistelaris.
@ExtendWith(MockitoExtension.class)
class OrganizationVerificationServiceTest {

    private static final byte[] PDF = "%PDF-1.7 carta firmada".getBytes(StandardCharsets.US_ASCII);

    @Mock
    private OrganizationVerificationRequestRepository requestRepository;
    @Mock
    private OrganizationVerificationDocumentRepository documentRepository;
    @Mock
    private OrganizationRepository organizationRepository;
    @Mock
    private OrganizationAdminRepository adminRepository;
    @Mock
    private ExperimentOrganizationLinkRepository linkRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private OrganizationVerificationMailService mailService;
    @Mock
    private AuditService auditService;
    @Mock
    private AdminAuditService adminAuditService;

    @InjectMocks
    private OrganizationVerificationService service;

    private User ana;
    private User revisora;
    private Organization ucm;

    @BeforeEach
    void setUp() {
        ana = new User("supa-ana", "ana.personal@gmail.com", UserRole.RESEARCHER);
        ana.setId(1L);
        revisora = new User("supa-revisora", "revision@epistelaris.com", UserRole.ADMIN);
        revisora.setId(9L);
        ucm = new Organization("Universidad Complutense de Madrid", OrganizationType.UNIVERSITY, "ES", true);
        ucm.setId(50L);
        ucm.setWebsite("https://www.ucm.es");

        lenient().when(requestRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private CreateVerificationRequest datos(String correo) {
        return new CreateVerificationRequest(correo, "Vicerrectora de Investigación", "Vicerrectorado",
                "Firmo los convenios de investigación de la universidad", null);
    }

    private OrganizationVerificationRequest solicitud(VerificationRequestStatus status) {
        OrganizationVerificationRequest s = new OrganizationVerificationRequest(ucm, ana);
        s.setId(7L);
        s.setStatus(status);
        s.setInstitutionalEmail("ana@ucm.es");
        s.setPosition("Vicerrectora");
        s.setJustification("Firmo los convenios");
        return s;
    }

    // Crea una solicitud y devuelve el codigo que se habria enviado por correo.
    private String crearYCapturarCodigo() {
        when(organizationRepository.findById(50L)).thenReturn(Optional.of(ucm));
        when(userRepository.findBySupabaseId("supa-ana")).thenReturn(Optional.of(ana));
        when(mailService.sendEmailCode(anyString(), anyString(), anyString(), anyInt())).thenReturn(true);

        service.createRequest(50L, datos("ana@ucm.es"), "supa-ana");

        ArgumentCaptor<String> codigo = ArgumentCaptor.forClass(String.class);
        verify(mailService).sendEmailCode(eq("ana@ucm.es"), anyString(), codigo.capture(), anyInt());
        return codigo.getValue();
    }

    // --- Crear la solicitud ---

    @Test
    void create_correoDelDominio_guardaSolicitudPendienteYEnviaCodigo() {
        when(organizationRepository.findById(50L)).thenReturn(Optional.of(ucm));
        when(userRepository.findBySupabaseId("supa-ana")).thenReturn(Optional.of(ana));
        when(mailService.sendEmailCode(anyString(), anyString(), anyString(), anyInt())).thenReturn(true);

        VerificationRequestDTO dto = service.createRequest(50L, datos("  Ana@PSI.ucm.es "), "supa-ana");

        assertEquals(VerificationRequestStatus.AWAITING_REQUIREMENTS, dto.status());
        assertEquals("ana@psi.ucm.es", dto.institutionalEmail());
        assertTrue(dto.emailSent());

        ArgumentCaptor<OrganizationVerificationRequest> guardada =
                ArgumentCaptor.forClass(OrganizationVerificationRequest.class);
        verify(requestRepository).save(guardada.capture());
        ArgumentCaptor<String> codigo = ArgumentCaptor.forClass(String.class);
        verify(mailService).sendEmailCode(eq("ana@psi.ucm.es"), anyString(), codigo.capture(), anyInt());
        assertTrue(codigo.getValue().matches("\\d{6}"));
        // Solo se guarda el hash, nunca el codigo.
        assertNotNull(guardada.getValue().getEmailCodeHash());
        assertNotEquals(codigo.getValue(), guardada.getValue().getEmailCodeHash());
    }

    @Test
    void create_correoDeOtroDominio_lanzaBadRequest() {
        when(organizationRepository.findById(50L)).thenReturn(Optional.of(ucm));
        when(userRepository.findBySupabaseId("supa-ana")).thenReturn(Optional.of(ana));

        assertThrows(BadRequestException.class,
                () -> service.createRequest(50L, datos("ana@noucm.es"), "supa-ana"));
        verify(requestRepository, never()).save(any());
        verify(mailService, never()).sendEmailCode(anyString(), anyString(), anyString(), anyInt());
    }

    @Test
    void create_organizacionSinWeb_lanzaBadRequest() {
        ucm.setWebsite(null);
        when(organizationRepository.findById(50L)).thenReturn(Optional.of(ucm));
        when(userRepository.findBySupabaseId("supa-ana")).thenReturn(Optional.of(ana));

        assertThrows(BadRequestException.class,
                () -> service.createRequest(50L, datos("ana@ucm.es"), "supa-ana"));
    }

    @Test
    void create_yaEsRepresentante_lanzaBadRequest() {
        when(organizationRepository.findById(50L)).thenReturn(Optional.of(ucm));
        when(userRepository.findBySupabaseId("supa-ana")).thenReturn(Optional.of(ana));
        when(adminRepository.existsByOrganizationIdAndUserSupabaseIdAndStatus(
                50L, "supa-ana", OrganizationAdminStatus.ACTIVE)).thenReturn(true);

        assertThrows(BadRequestException.class,
                () -> service.createRequest(50L, datos("ana@ucm.es"), "supa-ana"));
    }

    @Test
    void create_conSolicitudEnCurso_lanzaBadRequest() {
        when(organizationRepository.findById(50L)).thenReturn(Optional.of(ucm));
        when(userRepository.findBySupabaseId("supa-ana")).thenReturn(Optional.of(ana));
        when(requestRepository.existsByOrganizationIdAndUserIdAndStatusIn(eq(50L), eq(1L), any()))
                .thenReturn(true);

        assertThrows(BadRequestException.class,
                () -> service.createRequest(50L, datos("ana@ucm.es"), "supa-ana"));
    }

    // --- Confirmar el correo ---

    @Test
    void confirmEmail_codigoCorrectoSinDocumento_confirmaPeroNoPasaARevision() {
        String codigo = crearYCapturarCodigo();
        ArgumentCaptor<OrganizationVerificationRequest> captor =
                ArgumentCaptor.forClass(OrganizationVerificationRequest.class);
        verify(requestRepository).save(captor.capture());
        OrganizationVerificationRequest s = captor.getValue();
        s.setId(7L);
        when(requestRepository.findById(7L)).thenReturn(Optional.of(s));

        VerificationRequestDTO dto = service.confirmEmail(7L, codigo, "supa-ana");

        assertNotNull(dto.emailVerifiedAt());
        assertEquals(VerificationRequestStatus.AWAITING_REQUIREMENTS, dto.status());
        verify(mailService, never()).notifyReviewTeam(anyString(), anyString());
    }

    @Test
    void confirmEmail_codigoCorrectoConDocumento_pasaARevisionYAvisaAlEquipo() {
        String codigo = crearYCapturarCodigo();
        ArgumentCaptor<OrganizationVerificationRequest> captor =
                ArgumentCaptor.forClass(OrganizationVerificationRequest.class);
        verify(requestRepository).save(captor.capture());
        OrganizationVerificationRequest s = captor.getValue();
        s.setId(7L);
        s.setDocumentUploadedAt(LocalDateTime.now());
        when(requestRepository.findById(7L)).thenReturn(Optional.of(s));

        VerificationRequestDTO dto = service.confirmEmail(7L, codigo, "supa-ana");

        assertEquals(VerificationRequestStatus.UNDER_REVIEW, dto.status());
        assertNotNull(dto.submittedAt());
        verify(mailService).notifyReviewTeam(ucm.getName(), ana.getEmail());
    }

    @Test
    void confirmEmail_codigoIncorrecto_sumaUnIntentoYLanzaBadRequest() {
        OrganizationVerificationRequest s = solicitud(VerificationRequestStatus.AWAITING_REQUIREMENTS);
        s.setEmailCodeHash(OrganizationVerificationService.sha256("123456".getBytes(StandardCharsets.UTF_8)));
        s.setEmailCodeExpiresAt(LocalDateTime.now().plusMinutes(10));
        when(requestRepository.findById(7L)).thenReturn(Optional.of(s));

        assertThrows(BadRequestException.class, () -> service.confirmEmail(7L, "000000", "supa-ana"));
        assertEquals(1, s.getEmailCodeAttempts());
        assertFalse(s.isEmailVerified());
        verify(requestRepository).save(s);
    }

    @Test
    void confirmEmail_intentosAgotados_rechazaInclusoElCodigoCorrecto() {
        OrganizationVerificationRequest s = solicitud(VerificationRequestStatus.AWAITING_REQUIREMENTS);
        s.setEmailCodeHash(OrganizationVerificationService.sha256("123456".getBytes(StandardCharsets.UTF_8)));
        s.setEmailCodeExpiresAt(LocalDateTime.now().plusMinutes(10));
        s.setEmailCodeAttempts(OrganizationVerificationService.MAX_CODE_ATTEMPTS);
        when(requestRepository.findById(7L)).thenReturn(Optional.of(s));

        assertThrows(BadRequestException.class, () -> service.confirmEmail(7L, "123456", "supa-ana"));
        assertFalse(s.isEmailVerified());
    }

    @Test
    void confirmEmail_codigoCaducado_lanzaBadRequest() {
        OrganizationVerificationRequest s = solicitud(VerificationRequestStatus.AWAITING_REQUIREMENTS);
        s.setEmailCodeHash(OrganizationVerificationService.sha256("123456".getBytes(StandardCharsets.UTF_8)));
        s.setEmailCodeExpiresAt(LocalDateTime.now().minusMinutes(1));
        when(requestRepository.findById(7L)).thenReturn(Optional.of(s));

        assertThrows(BadRequestException.class, () -> service.confirmEmail(7L, "123456", "supa-ana"));
        assertFalse(s.isEmailVerified());
    }

    @Test
    void confirmEmail_solicitudDeOtraPersona_lanzaForbidden() {
        when(requestRepository.findById(7L)).thenReturn(Optional.of(solicitud(VerificationRequestStatus.AWAITING_REQUIREMENTS)));

        assertThrows(ForbiddenException.class, () -> service.confirmEmail(7L, "123456", "supa-otro"));
    }

    @Test
    void resendCode_antesDeUnMinuto_lanzaBadRequest() {
        OrganizationVerificationRequest s = solicitud(VerificationRequestStatus.AWAITING_REQUIREMENTS);
        s.setEmailCodeSentAt(LocalDateTime.now().minusSeconds(10));
        when(requestRepository.findById(7L)).thenReturn(Optional.of(s));

        assertThrows(BadRequestException.class, () -> service.resendCode(7L, "supa-ana"));
        verify(mailService, never()).sendEmailCode(anyString(), anyString(), anyString(), anyInt());
    }

    // --- Documento firmado ---

    @Test
    void uploadDocument_noEsPdf_lanzaBadRequest() {
        when(requestRepository.findById(7L)).thenReturn(Optional.of(solicitud(VerificationRequestStatus.AWAITING_REQUIREMENTS)));

        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        assertThrows(BadRequestException.class, () -> service.uploadDocument(7L, "carta.pdf", png, "supa-ana"));
        verify(documentRepository, never()).save(any());
    }

    @Test
    void uploadDocument_demasiadoGrande_lanzaBadRequest() {
        when(requestRepository.findById(7L)).thenReturn(Optional.of(solicitud(VerificationRequestStatus.AWAITING_REQUIREMENTS)));

        byte[] enorme = new byte[(int) OrganizationVerificationService.MAX_DOCUMENT_BYTES + 1];
        System.arraycopy(PDF, 0, enorme, 0, PDF.length);
        assertThrows(BadRequestException.class, () -> service.uploadDocument(7L, "carta.pdf", enorme, "supa-ana"));
    }

    @Test
    void uploadDocument_conCorreoYaConfirmado_pasaARevision() {
        OrganizationVerificationRequest s = solicitud(VerificationRequestStatus.AWAITING_REQUIREMENTS);
        s.setEmailVerifiedAt(LocalDateTime.now());
        when(requestRepository.findById(7L)).thenReturn(Optional.of(s));

        VerificationRequestDTO dto = service.uploadDocument(7L, "C:\\Users\\ana\\carta \"firmada\".pdf", PDF, "supa-ana");

        assertEquals(VerificationRequestStatus.UNDER_REVIEW, dto.status());
        assertEquals("carta firmada.pdf", dto.documentFilename());
        assertEquals(OrganizationVerificationService.sha256(PDF), dto.documentSha256());
        verify(documentRepository).save(any());
        verify(mailService).notifyReviewTeam(ucm.getName(), ana.getEmail());
    }

    @Test
    void uploadDocument_enRevision_yaNoAdmiteCambios() {
        when(requestRepository.findById(7L)).thenReturn(Optional.of(solicitud(VerificationRequestStatus.UNDER_REVIEW)));

        assertThrows(BadRequestException.class, () -> service.uploadDocument(7L, "otra.pdf", PDF, "supa-ana"));
        verify(documentRepository, never()).save(any());
    }

    // --- Revision de Epistelaris ---

    @Test
    void approve_haceRepresentanteActivoYVerificaLaOrganizacion() {
        Organization manual = new Organization("Instituto Nuevo", OrganizationType.INSTITUTE, "ES", false);
        manual.setId(60L);
        manual.setWebsite("https://instituto.es");
        OrganizationVerificationRequest s = new OrganizationVerificationRequest(manual, ana);
        s.setId(7L);
        s.setStatus(VerificationRequestStatus.UNDER_REVIEW);
        when(requestRepository.findById(7L)).thenReturn(Optional.of(s));
        when(userRepository.findBySupabaseId("supa-revisora")).thenReturn(Optional.of(revisora));
        when(adminRepository.findByOrganizationIdAndUserId(60L, 1L)).thenReturn(Optional.empty());

        VerificationRequestDTO dto = service.approve(7L, "Carta comprobada por teléfono", "supa-revisora");

        assertEquals(VerificationRequestStatus.APPROVED, dto.status());
        assertTrue(manual.isVerified());
        assertEquals(revisora, manual.getVerifiedBy());
        ArgumentCaptor<OrganizationAdmin> admin = ArgumentCaptor.forClass(OrganizationAdmin.class);
        verify(adminRepository).save(admin.capture());
        assertEquals(OrganizationAdminStatus.ACTIVE, admin.getValue().getStatus());
        assertEquals(ana, admin.getValue().getUser());
        verify(mailService).notifyDecision(ana.getEmail(), "Instituto Nuevo", true, "Carta comprobada por teléfono");
    }

    @Test
    void approve_reactivaUnAdministradorHeredadoEnPending() {
        OrganizationVerificationRequest s = solicitud(VerificationRequestStatus.UNDER_REVIEW);
        OrganizationAdmin heredado = new OrganizationAdmin(ucm, ana, OrganizationAdminStatus.PENDING);
        when(requestRepository.findById(7L)).thenReturn(Optional.of(s));
        when(userRepository.findBySupabaseId("supa-revisora")).thenReturn(Optional.of(revisora));
        when(adminRepository.findByOrganizationIdAndUserId(50L, 1L)).thenReturn(Optional.of(heredado));

        service.approve(7L, null, "supa-revisora");

        assertEquals(OrganizationAdminStatus.ACTIVE, heredado.getStatus());
        verify(adminRepository).save(heredado);
    }

    @Test
    void approve_solicitudSinCompletar_lanzaBadRequest() {
        when(requestRepository.findById(7L)).thenReturn(Optional.of(solicitud(VerificationRequestStatus.AWAITING_REQUIREMENTS)));

        assertThrows(BadRequestException.class, () -> service.approve(7L, null, "supa-revisora"));
        verify(adminRepository, never()).save(any());
    }

    @Test
    void reject_sinMotivo_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () -> service.reject(7L, "  ", "supa-revisora"));
        verify(requestRepository, never()).save(any());
    }

    @Test
    void reject_conMotivo_rechazaYAvisaAlSolicitante() {
        when(requestRepository.findById(7L)).thenReturn(Optional.of(solicitud(VerificationRequestStatus.UNDER_REVIEW)));
        when(userRepository.findBySupabaseId("supa-revisora")).thenReturn(Optional.of(revisora));

        VerificationRequestDTO dto = service.reject(7L, "La carta no está firmada", "supa-revisora");

        assertEquals(VerificationRequestStatus.REJECTED, dto.status());
        verify(mailService).notifyDecision(ana.getEmail(), ucm.getName(), false, "La carta no está firmada");
        verify(adminRepository, never()).save(any());
    }

    // --- Revocacion ---

    @Test
    void revoke_retiraLaAutoridadPeroConservaLasAfiliacionesSiNoSePide() {
        OrganizationAdmin activo = new OrganizationAdmin(ucm, ana, OrganizationAdminStatus.ACTIVE);
        when(requestRepository.findById(7L)).thenReturn(Optional.of(solicitud(VerificationRequestStatus.APPROVED)));
        when(userRepository.findBySupabaseId("supa-revisora")).thenReturn(Optional.of(revisora));
        when(adminRepository.findByOrganizationIdAndUserId(50L, 1L)).thenReturn(Optional.of(activo));

        VerificationRequestDTO dto = service.revoke(7L, "Ha dejado el cargo", false, "supa-revisora");

        assertEquals(VerificationRequestStatus.REVOKED, dto.status());
        assertEquals(OrganizationAdminStatus.REVOKED, activo.getStatus());
        verify(linkRepository, never()).findByOrganizationIdAndDecidedByIdAndStatus(any(), any(), any());
        verify(mailService).notifyRevocation(ana.getEmail(), ucm.getName(), "Ha dejado el cargo");
    }

    @Test
    void revoke_porSuplantacion_anulaLasAfiliacionesQueAprobo() {
        Experiment estudio = new Experiment();
        ExperimentOrganizationLink aprobada = new ExperimentOrganizationLink(estudio, ucm, ana);
        aprobada.setStatus(AffiliationStatus.APPROVED);
        aprobada.setDecidedBy(ana);
        when(requestRepository.findById(7L)).thenReturn(Optional.of(solicitud(VerificationRequestStatus.APPROVED)));
        when(userRepository.findBySupabaseId("supa-revisora")).thenReturn(Optional.of(revisora));
        when(adminRepository.findByOrganizationIdAndUserId(50L, 1L)).thenReturn(Optional.empty());
        when(linkRepository.findByOrganizationIdAndDecidedByIdAndStatus(50L, 1L, AffiliationStatus.APPROVED))
                .thenReturn(List.of(aprobada));

        service.revoke(7L, "Suplantación denunciada por la universidad", true, "supa-revisora");

        assertEquals(AffiliationStatus.REJECTED, aprobada.getStatus());
        assertEquals(revisora, aprobada.getDecidedBy());
        verify(auditService).record(eq(estudio), eq(revisora), eq(ExperimentAuditAction.AFFILIATION_REJECTED),
                eq(ucm.getName()), anyString());
    }

    @Test
    void revoke_solicitudNoAprobada_lanzaBadRequest() {
        when(requestRepository.findById(7L)).thenReturn(Optional.of(solicitud(VerificationRequestStatus.UNDER_REVIEW)));

        assertThrows(BadRequestException.class, () -> service.revoke(7L, "x", false, "supa-revisora"));
    }

    // --- Utilidades ---

    @Test
    void sanitizeFilename_quitaRutasYComillas() {
        assertEquals("carta.pdf", OrganizationVerificationService.sanitizeFilename("/tmp/../carta.pdf"));
        assertEquals("documento.pdf", OrganizationVerificationService.sanitizeFilename(null));
        assertEquals("a b.pdf", OrganizationVerificationService.sanitizeFilename("a \"b\".pdf"));
    }
}
