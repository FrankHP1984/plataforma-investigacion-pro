package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.AffiliationDTO;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.model.AffiliationStatus;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentOrganizationLink;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.model.Organization;
import com.research.experimentplatform.model.OrganizationAdmin;
import com.research.experimentplatform.model.OrganizationAdminStatus;
import com.research.experimentplatform.model.OrganizationType;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.ExperimentOrganizationLinkRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.OrganizationAdminRepository;
import com.research.experimentplatform.repository.OrganizationRepository;
import com.research.experimentplatform.repository.UserRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Fase D: afiliacion institucional. El eje de estos tests es la separacion de autoridad -- el
// investigador principal solicita, la organizacion decide -- y el mecanismo de reclamacion por
// dominio de correo para las organizaciones precargadas que nadie ha reclamado todavia.
@ExtendWith(MockitoExtension.class)
class OrganizationAffiliationServiceTest {

    @Mock
    private ExperimentOrganizationLinkRepository linkRepository;
    @Mock
    private OrganizationAdminRepository adminRepository;
    @Mock
    private OrganizationRepository organizationRepository;
    @Mock
    private ExperimentRepository experimentRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private OwnershipChecker ownershipChecker;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private OrganizationAffiliationService service;

    private User pi;
    private User adminOrg;
    private Experiment experimento;
    private Organization ucm;

    @BeforeEach
    void setUp() {
        pi = new User("supa-pi", "ana@ucm.es", UserRole.RESEARCHER);
        pi.setId(1L);
        adminOrg = new User("supa-admin", "vicerrectorado@ucm.es", UserRole.RESEARCHER);
        adminOrg.setId(2L);

        experimento = new Experiment("Estudio", null, DesignType.LONGITUDINAL,
                ExperimentStatus.DRAFT, pi);
        experimento.setId(10L);

        ucm = new Organization("Universidad Complutense de Madrid", OrganizationType.UNIVERSITY, "ES", true);
        ucm.setId(50L);
        ucm.setWebsite("https://www.ucm.es");
    }

    private ExperimentOrganizationLink link(Long id, AffiliationStatus status) {
        ExperimentOrganizationLink l = new ExperimentOrganizationLink(experimento, ucm, pi);
        l.setId(id);
        l.setStatus(status);
        return l;
    }

    private void dadoExperimentoExiste() {
        when(experimentRepository.findById(10L)).thenReturn(Optional.of(experimento));
    }

    // --- Solicitar la afiliacion ---

    @Test
    void requestAffiliation_naceSiemprePendienteDeAprobacion() {
        dadoExperimentoExiste();
        when(organizationRepository.findById(50L)).thenReturn(Optional.of(ucm));
        when(linkRepository.findByExperimentIdAndOrganizationIdAndStatusIn(anyLong(), anyLong(), any()))
                .thenReturn(List.of());
        when(userRepository.findBySupabaseId("supa-pi")).thenReturn(Optional.of(pi));
        when(linkRepository.save(any(ExperimentOrganizationLink.class))).thenAnswer(i -> i.getArgument(0));

        AffiliationDTO dto = service.requestAffiliation(10L, 50L, "supa-pi");

        // Nunca se afilia de forma automatica: la autoridad es de la institucion.
        assertEquals(AffiliationStatus.PENDING_APPROVAL, dto.status());
        assertEquals("Universidad Complutense de Madrid", dto.organizationName());
        assertNull(dto.decidedAt());
    }

    @Test
    void requestAffiliation_quienNoEsPi_lanzaForbidden() {
        dadoExperimentoExiste();
        doThrow(new ForbiddenException("solo el PI"))
                .when(ownershipChecker).checkPrincipalInvestigator(experimento, "supa-colab");

        assertThrows(ForbiddenException.class,
                () -> service.requestAffiliation(10L, 50L, "supa-colab"));
        verify(linkRepository, never()).save(any());
    }

    @Test
    void requestAffiliation_conSolicitudVigente_lanzaBadRequest() {
        dadoExperimentoExiste();
        when(organizationRepository.findById(50L)).thenReturn(Optional.of(ucm));
        when(linkRepository.findByExperimentIdAndOrganizationIdAndStatusIn(anyLong(), anyLong(), any()))
                .thenReturn(List.of(link(1L, AffiliationStatus.PENDING_APPROVAL)));

        assertThrows(BadRequestException.class,
                () -> service.requestAffiliation(10L, 50L, "supa-pi"));
    }

    @Test
    void withdraw_retiraLaSolicitudSinBorrarla() {
        dadoExperimentoExiste();
        ExperimentOrganizationLink l = link(7L, AffiliationStatus.PENDING_APPROVAL);
        when(linkRepository.findById(7L)).thenReturn(Optional.of(l));
        when(userRepository.findBySupabaseId("supa-pi")).thenReturn(Optional.of(pi));

        service.withdraw(10L, 7L, "supa-pi");

        assertEquals(AffiliationStatus.WITHDRAWN, l.getStatus());
        verify(linkRepository, never()).delete(any());
    }

    // --- Resolver la afiliacion (lado de la organizacion) ---

    @Test
    void approve_siendoAdminDeLaOrganizacion_apruebaLaAfiliacion() {
        ExperimentOrganizationLink l = link(7L, AffiliationStatus.PENDING_APPROVAL);
        when(linkRepository.findById(7L)).thenReturn(Optional.of(l));
        when(adminRepository.existsByOrganizationIdAndUserSupabaseIdAndStatus(
                50L, "supa-admin", OrganizationAdminStatus.ACTIVE)).thenReturn(true);
        when(userRepository.findBySupabaseId("supa-admin")).thenReturn(Optional.of(adminOrg));
        when(linkRepository.save(any(ExperimentOrganizationLink.class))).thenAnswer(i -> i.getArgument(0));

        AffiliationDTO dto = service.approve(7L, "supa-admin");

        assertEquals(AffiliationStatus.APPROVED, dto.status());
        assertEquals(adminOrg, l.getDecidedBy());
    }

    @Test
    void reject_siendoAdminDeLaOrganizacion_rechazaLaAfiliacion() {
        ExperimentOrganizationLink l = link(7L, AffiliationStatus.PENDING_APPROVAL);
        when(linkRepository.findById(7L)).thenReturn(Optional.of(l));
        when(adminRepository.existsByOrganizationIdAndUserSupabaseIdAndStatus(
                50L, "supa-admin", OrganizationAdminStatus.ACTIVE)).thenReturn(true);
        when(userRepository.findBySupabaseId("supa-admin")).thenReturn(Optional.of(adminOrg));
        when(linkRepository.save(any(ExperimentOrganizationLink.class))).thenAnswer(i -> i.getArgument(0));

        assertEquals(AffiliationStatus.REJECTED, service.reject(7L, "supa-admin").status());
    }

    // El nucleo del plan: ni siquiera el investigador principal puede aprobar su propia afiliacion.
    @Test
    void approve_siendoElPiPeroNoAdminDeLaOrganizacion_lanzaForbidden() {
        ExperimentOrganizationLink l = link(7L, AffiliationStatus.PENDING_APPROVAL);
        when(linkRepository.findById(7L)).thenReturn(Optional.of(l));
        when(adminRepository.existsByOrganizationIdAndUserSupabaseIdAndStatus(
                50L, "supa-pi", OrganizationAdminStatus.ACTIVE)).thenReturn(false);

        assertThrows(ForbiddenException.class, () -> service.approve(7L, "supa-pi"));
    }

    @Test
    void approve_solicitudYaResuelta_lanzaBadRequest() {
        ExperimentOrganizationLink l = link(7L, AffiliationStatus.APPROVED);
        when(linkRepository.findById(7L)).thenReturn(Optional.of(l));
        when(adminRepository.existsByOrganizationIdAndUserSupabaseIdAndStatus(
                50L, "supa-admin", OrganizationAdminStatus.ACTIVE)).thenReturn(true);

        assertThrows(BadRequestException.class, () -> service.approve(7L, "supa-admin"));
    }

    // --- Reclamar una organizacion por dominio de correo ---

    @Test
    void claim_correoDelDominioInstitucional_creaAdministradorActivo() {
        when(organizationRepository.findById(50L)).thenReturn(Optional.of(ucm));
        when(adminRepository.existsByOrganizationIdAndStatus(50L, OrganizationAdminStatus.ACTIVE))
                .thenReturn(false);
        when(userRepository.findBySupabaseId("supa-pi")).thenReturn(Optional.of(pi));

        service.claimOrganization(50L, "supa-pi");

        ArgumentCaptor<OrganizationAdmin> captor = ArgumentCaptor.forClass(OrganizationAdmin.class);
        verify(adminRepository).save(captor.capture());
        assertEquals(OrganizationAdminStatus.ACTIVE, captor.getValue().getStatus());
        assertEquals(pi, captor.getValue().getUser());
    }

    @Test
    void claim_correoDeOtroDominio_lanzaBadRequest() {
        User ajeno = new User("supa-ajeno", "alguien@gmail.com", UserRole.RESEARCHER);
        when(organizationRepository.findById(50L)).thenReturn(Optional.of(ucm));
        when(adminRepository.existsByOrganizationIdAndStatus(50L, OrganizationAdminStatus.ACTIVE))
                .thenReturn(false);
        when(userRepository.findBySupabaseId("supa-ajeno")).thenReturn(Optional.of(ajeno));

        assertThrows(BadRequestException.class, () -> service.claimOrganization(50L, "supa-ajeno"));
        verify(adminRepository, never()).save(any());
    }

    @Test
    void claim_organizacionYaReclamada_lanzaBadRequest() {
        when(organizationRepository.findById(50L)).thenReturn(Optional.of(ucm));
        when(adminRepository.existsByOrganizationIdAndStatus(50L, OrganizationAdminStatus.ACTIVE))
                .thenReturn(true);
        when(adminRepository.existsByOrganizationIdAndUserSupabaseIdAndStatus(
                50L, "supa-pi", OrganizationAdminStatus.ACTIVE)).thenReturn(false);

        assertThrows(BadRequestException.class, () -> service.claimOrganization(50L, "supa-pi"));
        verify(adminRepository, never()).save(any());
    }

    @Test
    void claim_organizacionSinSitioWeb_lanzaBadRequest() {
        ucm.setWebsite(null);
        when(organizationRepository.findById(50L)).thenReturn(Optional.of(ucm));
        when(adminRepository.existsByOrganizationIdAndStatus(50L, OrganizationAdminStatus.ACTIVE))
                .thenReturn(false);

        assertThrows(BadRequestException.class, () -> service.claimOrganization(50L, "supa-pi"));
    }

    // --- Extraccion del dominio y pertenencia ---

    @Test
    void domainOf_limpiaProtocoloWwwRutaYPuerto() {
        assertEquals("ucm.es", OrganizationAffiliationService.domainOf("https://www.ucm.es"));
        assertEquals("ucm.es", OrganizationAffiliationService.domainOf("http://ucm.es/estudios"));
        assertEquals("ucm.es", OrganizationAffiliationService.domainOf("https://www.ucm.es:8443/x"));
        assertEquals("web.ub.edu", OrganizationAffiliationService.domainOf("https://web.ub.edu"));
        assertNull(OrganizationAffiliationService.domainOf("  "));
        assertNull(OrganizationAffiliationService.domainOf(null));
    }

    @Test
    void emailBelongsToDomain_aceptaSubdominiosPeroNoDominiosParecidos() {
        assertTrue(OrganizationAffiliationService.emailBelongsToDomain("ana@ucm.es", "ucm.es"));
        // Un departamento con subdominio propio sigue perteneciendo a la universidad.
        assertTrue(OrganizationAffiliationService.emailBelongsToDomain("ana@psi.ucm.es", "ucm.es"));
        // No debe colarse un dominio que solo termina igual.
        assertFalse(OrganizationAffiliationService.emailBelongsToDomain("ana@noucm.es", "ucm.es"));
        assertFalse(OrganizationAffiliationService.emailBelongsToDomain("ana@gmail.com", "ucm.es"));
        assertFalse(OrganizationAffiliationService.emailBelongsToDomain("sin-arroba", "ucm.es"));
        assertFalse(OrganizationAffiliationService.emailBelongsToDomain(null, "ucm.es"));
    }

    // --- Lectura ---

    @Test
    void listForExperiment_sinPermisoDeLectura_lanzaForbidden() {
        dadoExperimentoExiste();
        when(ownershipChecker.canView(experimento, "supa-ajeno")).thenReturn(false);

        assertThrows(ForbiddenException.class, () -> service.listForExperiment(10L, "supa-ajeno"));
    }

    @Test
    void listForExperiment_indicaSiLaOrganizacionTieneAdministrador() {
        dadoExperimentoExiste();
        when(ownershipChecker.canView(experimento, "supa-pi")).thenReturn(true);
        when(linkRepository.findByExperimentId(10L))
                .thenReturn(List.of(link(7L, AffiliationStatus.PENDING_APPROVAL)));
        when(adminRepository.existsByOrganizationIdAndStatus(50L, OrganizationAdminStatus.ACTIVE))
                .thenReturn(false);

        List<AffiliationDTO> afiliaciones = service.listForExperiment(10L, "supa-pi");

        // Sin administrador, la solicitud puede quedarse pendiente indefinidamente: la interfaz
        // necesita poder explicarlo en vez de dejar al investigador esperando.
        assertEquals(1, afiliaciones.size());
        assertFalse(afiliaciones.get(0).organizationHasAdmin());
    }

    @Test
    void pendingForAdmin_reuneLasSolicitudesDeTodasSusOrganizaciones() {
        OrganizationAdmin adminUcm = new OrganizationAdmin(ucm, adminOrg, OrganizationAdminStatus.ACTIVE);
        when(adminRepository.findByUserSupabaseIdAndStatus("supa-admin", OrganizationAdminStatus.ACTIVE))
                .thenReturn(List.of(adminUcm));
        when(linkRepository.findByOrganizationIdAndStatus(50L, AffiliationStatus.PENDING_APPROVAL))
                .thenReturn(List.of(link(7L, AffiliationStatus.PENDING_APPROVAL)));
        when(adminRepository.existsByOrganizationIdAndStatus(anyLong(), any())).thenReturn(true);

        assertEquals(1, service.pendingForAdmin("supa-admin").size());
    }
}
