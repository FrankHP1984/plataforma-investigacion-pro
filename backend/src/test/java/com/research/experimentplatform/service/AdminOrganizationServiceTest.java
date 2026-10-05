package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.AdminOrganizationDTO;
import com.research.experimentplatform.dto.AdminUpdateOrganizationRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.AdminAction;
import com.research.experimentplatform.model.AffiliationStatus;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentOrganizationLink;
import com.research.experimentplatform.model.Organization;
import com.research.experimentplatform.model.OrganizationAdmin;
import com.research.experimentplatform.model.OrganizationAdminStatus;
import com.research.experimentplatform.model.OrganizationLogo;
import com.research.experimentplatform.model.OrganizationType;
import com.research.experimentplatform.model.OrganizationVerificationRequest;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.model.VerificationRequestStatus;
import com.research.experimentplatform.repository.ExperimentOrganizationLinkRepository;
import com.research.experimentplatform.repository.OrganizationAdminRepository;
import com.research.experimentplatform.repository.OrganizationLogoRepository;
import com.research.experimentplatform.repository.OrganizationRepository;
import com.research.experimentplatform.repository.OrganizationVerificationRequestRepository;
import com.research.experimentplatform.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminOrganizationServiceTest {

    @Mock
    private OrganizationRepository organizationRepository;
    @Mock
    private ExperimentOrganizationLinkRepository linkRepository;
    @Mock
    private OrganizationAdminRepository adminRepository;
    @Mock
    private OrganizationVerificationRequestRepository requestRepository;
    @Mock
    private OrganizationLogoRepository logoRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private AdminAuditService auditService;

    @InjectMocks
    private AdminOrganizationService service;

    private User admin;
    private User ana;
    private Organization ucm;
    private Organization duplicado;

    @BeforeEach
    void setUp() {
        admin = new User("supa-admin", "creador@epistelaris.test", UserRole.ADMIN);
        admin.setId(1L);
        ana = new User("supa-ana", "ana@ucm.es", UserRole.RESEARCHER);
        ana.setId(2L);
        ucm = new Organization("Universidad Complutense de Madrid", OrganizationType.UNIVERSITY, "ES", true);
        ucm.setId(50L);
        ucm.setRorId("02p0gd045");
        ucm.setWebsite("https://www.ucm.es");
        duplicado = new Organization("UCM", OrganizationType.UNIVERSITY, "ES", false);
        duplicado.setId(60L);

        lenient().when(userRepository.findBySupabaseId("supa-admin")).thenReturn(Optional.of(admin));
        lenient().when(organizationRepository.findById(50L)).thenReturn(Optional.of(ucm));
        lenient().when(organizationRepository.findById(60L)).thenReturn(Optional.of(duplicado));
        lenient().when(organizationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(organizationRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private AdminUpdateOrganizationRequest edicion(String nombre, String web, boolean verificada, Long padre) {
        return new AdminUpdateOrganizationRequest(nombre, OrganizationType.UNIVERSITY, web, "es", null, padre,
                verificada, "Corrección de datos");
    }

    // --- Corregir ---

    @Test
    void update_corrigeLaWebYRegistraSoloLoQueCambia() {
        duplicado.setWebsite("https://ucm.com");

        AdminOrganizationDTO dto = service.update(60L, edicion("UCM", "https://www.ucm.es", false, null), "supa-admin");

        assertEquals("https://www.ucm.es", dto.website());
        ArgumentCaptor<String> resumen = ArgumentCaptor.forClass(String.class);
        verify(auditService).record(eq(admin), eq(AdminAction.ORGANIZATION_UPDATED), anyString(), eq(60L),
                anyString(), resumen.capture(), eq("Corrección de datos"));
        assertTrue(resumen.getValue().contains("web: https://ucm.com -> https://www.ucm.es"));
        assertFalse(resumen.getValue().contains("nombre"));
    }

    @Test
    void update_marcarVerificada_guardaQuienYCuando() {
        service.update(60L, edicion("UCM", null, true, null), "supa-admin");

        assertTrue(duplicado.isVerified());
        assertEquals(admin, duplicado.getVerifiedBy());
        assertNotNull(duplicado.getVerifiedAt());
    }

    @Test
    void update_sinCambios_noRegistraNada() {
        service.update(50L, new AdminUpdateOrganizationRequest(ucm.getName(), OrganizationType.UNIVERSITY,
                ucm.getWebsite(), "ES", ucm.getRorId(), null, true, "Nada"), "supa-admin");

        verify(auditService, never()).record(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_padreQueCreariaUnCiclo_seRechaza() {
        Organization departamento = new Organization("Facultad de Psicología", OrganizationType.DEPARTMENT, "ES", false);
        departamento.setId(70L);
        departamento.setParentOrganization(ucm);
        when(organizationRepository.findById(70L)).thenReturn(Optional.of(departamento));

        // La UCM no puede tener como padre a su propio departamento.
        assertThrows(BadRequestException.class, () -> service.update(50L,
                new AdminUpdateOrganizationRequest(ucm.getName(), OrganizationType.UNIVERSITY, ucm.getWebsite(), "ES",
                        ucm.getRorId(), 70L, true, "x"), "supa-admin"));
    }

    @Test
    void update_rorDeOtraOrganizacion_seRechaza() {
        when(organizationRepository.findByRorId("02p0gd045")).thenReturn(Optional.of(ucm));

        assertThrows(BadRequestException.class, () -> service.update(60L,
                new AdminUpdateOrganizationRequest("UCM", OrganizationType.UNIVERSITY, null, "ES", "02p0gd045", null,
                        false, "x"), "supa-admin"));
    }

    @Test
    void update_organizacionRetirada_seRechaza() {
        duplicado.setRetiredAt(LocalDateTime.now());

        assertThrows(BadRequestException.class,
                () -> service.update(60L, edicion("UCM", null, false, null), "supa-admin"));
    }

    // --- Fusionar ---

    @Test
    void merge_trasladaAfiliacionesYRepresentantesYRetiraElDuplicado() {
        Experiment estudio = new Experiment();
        estudio.setId(5L);
        ExperimentOrganizationLink link = new ExperimentOrganizationLink(estudio, duplicado, ana);
        link.setStatus(AffiliationStatus.APPROVED);
        OrganizationAdmin rep = new OrganizationAdmin(duplicado, ana, OrganizationAdminStatus.ACTIVE);
        when(linkRepository.findByOrganizationId(60L)).thenReturn(List.of(link));
        when(linkRepository.findByExperimentIdAndOrganizationIdAndStatusIn(eq(5L), eq(50L), any())).thenReturn(List.of());
        when(adminRepository.findByOrganizationId(60L)).thenReturn(List.of(rep));
        when(adminRepository.findByOrganizationIdAndUserId(50L, 2L)).thenReturn(Optional.empty());

        service.merge(60L, 50L, "Es la misma universidad", "supa-admin");

        assertEquals(ucm, link.getOrganization());
        assertEquals(AffiliationStatus.APPROVED, link.getStatus());
        assertEquals(ucm, rep.getOrganization());
        assertNotNull(duplicado.getRetiredAt());
        assertEquals(ucm, duplicado.getMergedInto());
        assertFalse(duplicado.isVerified());
        verify(auditService).record(eq(admin), eq(AdminAction.ORGANIZATION_MERGED), anyString(), eq(60L),
                eq("UCM"), anyString(), eq("Es la misma universidad"));
    }

    @Test
    void merge_siElEstudioYaEstabaAfiliadoAlDestino_retiraLaAfiliacionDuplicada() {
        Experiment estudio = new Experiment();
        estudio.setId(5L);
        ExperimentOrganizationLink link = new ExperimentOrganizationLink(estudio, duplicado, ana);
        link.setStatus(AffiliationStatus.PENDING_APPROVAL);
        ExperimentOrganizationLink yaEnDestino = new ExperimentOrganizationLink(estudio, ucm, ana);
        when(linkRepository.findByOrganizationId(60L)).thenReturn(List.of(link));
        when(linkRepository.findByExperimentIdAndOrganizationIdAndStatusIn(eq(5L), eq(50L), any()))
                .thenReturn(List.of(yaEnDestino));

        service.merge(60L, 50L, "Duplicado", "supa-admin");

        assertEquals(AffiliationStatus.WITHDRAWN, link.getStatus());
        assertEquals(duplicado, link.getOrganization());
    }

    @Test
    void merge_representanteEnAmbas_conservaElEstadoActivo() {
        OrganizationAdmin enDuplicado = new OrganizationAdmin(duplicado, ana, OrganizationAdminStatus.ACTIVE);
        OrganizationAdmin enDestino = new OrganizationAdmin(ucm, ana, OrganizationAdminStatus.PENDING);
        when(adminRepository.findByOrganizationId(60L)).thenReturn(List.of(enDuplicado));
        when(adminRepository.findByOrganizationIdAndUserId(50L, 2L)).thenReturn(Optional.of(enDestino));

        service.merge(60L, 50L, "Duplicado", "supa-admin");

        assertEquals(OrganizationAdminStatus.ACTIVE, enDestino.getStatus());
        verify(adminRepository).delete(enDuplicado);
    }

    @Test
    void merge_heredaElLogoYElRorSiElDestinoNoLosTiene() {
        ucm.setRorId(null);
        duplicado.setRorId("abc123");
        when(logoRepository.findById(60L)).thenReturn(Optional.of(new OrganizationLogo(60L, "image/png", new byte[]{1})));
        when(logoRepository.existsById(50L)).thenReturn(false);

        service.merge(60L, 50L, "Duplicado", "supa-admin");

        ArgumentCaptor<OrganizationLogo> logo = ArgumentCaptor.forClass(OrganizationLogo.class);
        verify(logoRepository).save(logo.capture());
        assertEquals(50L, logo.getValue().getOrganizationId());
        assertNotNull(ucm.getLogoUpdatedAt());
        assertEquals("abc123", ucm.getRorId());
        assertNull(duplicado.getRorId());
    }

    @Test
    void merge_consigoMisma_seRechaza() {
        assertThrows(BadRequestException.class, () -> service.merge(50L, 50L, "x", "supa-admin"));
    }

    // --- Retirar ---

    @Test
    void retire_quitaVerificacionRepresentantesYSolicitudesEnCurso() {
        OrganizationAdmin rep = new OrganizationAdmin(ucm, ana, OrganizationAdminStatus.ACTIVE);
        OrganizationVerificationRequest enCurso = new OrganizationVerificationRequest(ucm, ana);
        enCurso.setStatus(VerificationRequestStatus.UNDER_REVIEW);
        Experiment estudio = new Experiment();
        ExperimentOrganizationLink pendiente = new ExperimentOrganizationLink(estudio, ucm, ana);
        when(adminRepository.findByOrganizationId(50L)).thenReturn(List.of(rep));
        when(requestRepository.findByOrganizationId(50L)).thenReturn(List.of(enCurso));
        when(linkRepository.findByOrganizationId(50L)).thenReturn(List.of(pendiente));

        AdminOrganizationDTO dto = service.retire(50L, "Organización falsa", "supa-admin");

        assertFalse(dto.verified());
        assertNotNull(dto.retiredAt());
        assertEquals(OrganizationAdminStatus.REVOKED, rep.getStatus());
        assertEquals(VerificationRequestStatus.REJECTED, enCurso.getStatus());
        assertEquals(AffiliationStatus.REJECTED, pendiente.getStatus());
        verify(auditService).record(eq(admin), eq(AdminAction.ORGANIZATION_RETIRED), anyString(), eq(50L),
                anyString(), anyString(), eq("Organización falsa"));
    }

    @Test
    void retire_yaRetirada_seRechaza() {
        ucm.setRetiredAt(LocalDateTime.now());

        assertThrows(BadRequestException.class, () -> service.retire(50L, "x", "supa-admin"));
        verify(adminRepository, never()).findByOrganizationId(anyLong());
    }
}
