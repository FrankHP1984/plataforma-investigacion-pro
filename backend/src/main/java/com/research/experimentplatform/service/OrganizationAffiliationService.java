package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.AffiliationDTO;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.AffiliationStatus;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentAuditAction;
import com.research.experimentplatform.model.ExperimentOrganizationLink;
import com.research.experimentplatform.model.Organization;
import com.research.experimentplatform.model.OrganizationAdmin;
import com.research.experimentplatform.model.OrganizationAdminStatus;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.repository.ExperimentOrganizationLinkRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.OrganizationAdminRepository;
import com.research.experimentplatform.repository.OrganizationRepository;
import com.research.experimentplatform.repository.UserRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import com.research.experimentplatform.validation.ValidationMessages;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

// Fase D del plan: afiliacion de un experimento a una organizacion.
//
// La regla que estructura todo este servicio es la separacion de autoridad entre investigador e
// institucion: el investigador principal SOLICITA la afiliacion, pero solo un administrador de
// esa organizacion puede concederla. Es lo unico que un PI no puede hacer unilateralmente sobre
// su propio experimento.
//
// Un experimento puede afiliarse a varias organizaciones a la vez, porque la colaboracion entre
// instituciones es habitual (un estudio conjunto de dos universidades). Cada afiliacion se
// aprueba por separado, por la institucion que corresponda.
@Service
public class OrganizationAffiliationService {

    // Estados que ocupan el "hueco" de una afiliacion: mientras uno de ellos este vigente no se
    // admite otra solicitud a la misma organizacion. Una rechazada o retirada si puede repetirse.
    private static final List<AffiliationStatus> ESTADOS_VIGENTES =
            List.of(AffiliationStatus.PENDING_APPROVAL, AffiliationStatus.APPROVED);

    private final ExperimentOrganizationLinkRepository linkRepository;
    private final OrganizationAdminRepository adminRepository;
    private final OrganizationRepository organizationRepository;
    private final ExperimentRepository experimentRepository;
    private final UserRepository userRepository;
    private final OwnershipChecker ownershipChecker;
    private final AuditService auditService;

    public OrganizationAffiliationService(ExperimentOrganizationLinkRepository linkRepository,
                                          OrganizationAdminRepository adminRepository,
                                          OrganizationRepository organizationRepository,
                                          ExperimentRepository experimentRepository,
                                          UserRepository userRepository,
                                          OwnershipChecker ownershipChecker,
                                          AuditService auditService) {
        this.auditService = auditService;
        this.linkRepository = linkRepository;
        this.adminRepository = adminRepository;
        this.organizationRepository = organizationRepository;
        this.experimentRepository = experimentRepository;
        this.userRepository = userRepository;
        this.ownershipChecker = ownershipChecker;
    }

    // --- Lado del investigador ---

    public List<AffiliationDTO> listForExperiment(Long experimentId, String supabaseId) {
        Experiment experiment = findExperiment(experimentId);
        if (!ownershipChecker.canView(experiment, supabaseId)) {
            throw new ForbiddenException("You don't have permission to view this experiment");
        }
        return linkRepository.findByExperimentId(experimentId).stream().map(this::toDTO).toList();
    }

    @Transactional
    public AffiliationDTO requestAffiliation(Long experimentId, Long organizationId, String supabaseId) {
        Experiment experiment = findExperiment(experimentId);
        // Afiliar el estudio a una institucion compromete al experimento entero: es una decision
        // del responsable ultimo, no de cualquier colaborador con permiso de edicion.
        ownershipChecker.checkPrincipalInvestigator(experiment, supabaseId);

        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.ORGANIZACION_NO_ENCONTRADA));

        boolean yaVigente = !linkRepository
                .findByExperimentIdAndOrganizationIdAndStatusIn(experimentId, organizationId, ESTADOS_VIGENTES)
                .isEmpty();
        if (yaVigente) {
            throw new BadRequestException(ValidationMessages.AFILIACION_YA_SOLICITADA);
        }

        User solicitante = findUser(supabaseId);
        // Nace siempre PENDING_APPROVAL: nunca se afilia de forma automatica, ni siquiera cuando
        // quien lo pide es administrador de esa misma organizacion.
        ExperimentOrganizationLink link =
                new ExperimentOrganizationLink(experiment, organization, solicitante);
        ExperimentOrganizationLink guardado = linkRepository.save(link);

        auditService.record(experiment, solicitante, ExperimentAuditAction.AFFILIATION_REQUESTED,
                organization.getName(), "Pendiente de aprobacion por la institucion");

        return toDTO(guardado);
    }

    // Retirar una solicitud aun sin resolver, o desafiliar el experimento de una organizacion.
    @Transactional
    public void withdraw(Long experimentId, Long linkId, String supabaseId) {
        Experiment experiment = findExperiment(experimentId);
        ownershipChecker.checkPrincipalInvestigator(experiment, supabaseId);

        ExperimentOrganizationLink link = findLink(linkId);
        if (!link.getExperiment().getId().equals(experimentId)) {
            throw new BadRequestException(ValidationMessages.AFILIACION_NO_PERTENECE_AL_EXPERIMENTO);
        }

        User actor = findUser(supabaseId);
        link.setStatus(AffiliationStatus.WITHDRAWN);
        link.setDecidedAt(LocalDateTime.now());
        link.setDecidedBy(actor);
        linkRepository.save(link);

        auditService.record(experiment, actor, ExperimentAuditAction.AFFILIATION_WITHDRAWN,
                link.getOrganization().getName(), "Retirada por el investigador principal");
    }

    // --- Lado de la organizacion ---

    // Solicitudes que este investigador puede resolver, de todas las organizaciones que administra.
    public List<AffiliationDTO> pendingForAdmin(String supabaseId) {
        return adminRepository.findByUserSupabaseIdAndStatus(supabaseId, OrganizationAdminStatus.ACTIVE)
                .stream()
                .flatMap(a -> linkRepository.findByOrganizationIdAndStatus(
                        a.getOrganization().getId(), AffiliationStatus.PENDING_APPROVAL).stream())
                .map(this::toDTO)
                .toList();
    }

    @Transactional
    public AffiliationDTO approve(Long linkId, String supabaseId) {
        return decide(linkId, supabaseId, AffiliationStatus.APPROVED);
    }

    @Transactional
    public AffiliationDTO reject(Long linkId, String supabaseId) {
        return decide(linkId, supabaseId, AffiliationStatus.REJECTED);
    }

    private AffiliationDTO decide(Long linkId, String supabaseId, AffiliationStatus decision) {
        ExperimentOrganizationLink link = findLink(linkId);

        boolean esAdmin = adminRepository.existsByOrganizationIdAndUserSupabaseIdAndStatus(
                link.getOrganization().getId(), supabaseId, OrganizationAdminStatus.ACTIVE);
        if (!esAdmin) {
            throw new ForbiddenException(ValidationMessages.AFILIACION_NO_ERES_ADMIN);
        }
        if (!link.isPending()) {
            throw new BadRequestException(ValidationMessages.AFILIACION_YA_RESUELTA);
        }

        User actor = findUser(supabaseId);
        link.setStatus(decision);
        link.setDecidedBy(actor);
        link.setDecidedAt(LocalDateTime.now());
        ExperimentOrganizationLink guardado = linkRepository.save(link);

        auditService.record(link.getExperiment(), actor,
                decision == AffiliationStatus.APPROVED
                        ? ExperimentAuditAction.AFFILIATION_APPROVED
                        : ExperimentAuditAction.AFFILIATION_REJECTED,
                link.getOrganization().getName(),
                "Decidido por un administrador de la organizacion");

        return toDTO(guardado);
    }

    // --- Reclamar una organizacion ---

    // Mecanismo del plan (seccion 7) para las organizaciones precargadas desde ROR, que nacen sin
    // administrador: quien se registre con un correo del mismo dominio que el sitio web de la
    // organizacion puede reclamarla. Se apoya en que Supabase ya ha verificado ese correo, asi
    // que el dominio es una prueba razonable de pertenencia a la institucion.
    //
    // Deliberadamente solo funciona mientras nadie la haya reclamado: en cuanto hay un
    // administrador, dar acceso a mas gente es decision suya, no de un automatismo.
    @Transactional
    public void claimOrganization(Long organizationId, String supabaseId) {
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.ORGANIZACION_NO_ENCONTRADA));

        if (adminRepository.existsByOrganizationIdAndStatus(organizationId, OrganizationAdminStatus.ACTIVE)) {
            boolean yaLaAdministro = adminRepository.existsByOrganizationIdAndUserSupabaseIdAndStatus(
                    organizationId, supabaseId, OrganizationAdminStatus.ACTIVE);
            throw new BadRequestException(yaLaAdministro
                    ? ValidationMessages.ORGANIZACION_YA_LA_ADMINISTRAS
                    : ValidationMessages.ORGANIZACION_YA_TIENE_ADMIN);
        }

        String dominioInstitucional = domainOf(organization.getWebsite());
        if (dominioInstitucional == null) {
            throw new BadRequestException(ValidationMessages.ORGANIZACION_SIN_WEB_NO_RECLAMABLE);
        }

        User usuario = findUser(supabaseId);
        if (!emailBelongsToDomain(usuario.getEmail(), dominioInstitucional)) {
            throw new BadRequestException(ValidationMessages.ORGANIZACION_DOMINIO_NO_COINCIDE);
        }

        adminRepository.save(new OrganizationAdmin(organization, usuario, OrganizationAdminStatus.ACTIVE));
    }

    // Extrae el dominio del sitio web, quitando protocolo, "www.", puerto y ruta.
    // "https://www.ucm.es/estudios" -> "ucm.es"
    static String domainOf(String website) {
        if (website == null || website.isBlank()) {
            return null;
        }
        String dominio = website.trim().toLowerCase()
                .replaceFirst("^https?://", "")
                .replaceFirst("^www\\.", "");
        int corte = dominio.indexOf('/');
        if (corte >= 0) {
            dominio = dominio.substring(0, corte);
        }
        corte = dominio.indexOf(':');
        if (corte >= 0) {
            dominio = dominio.substring(0, corte);
        }
        return dominio.isBlank() ? null : dominio;
    }

    // Acepta el dominio exacto y sus subdominios: alguien de "@psi.ucm.es" pertenece a "ucm.es",
    // pero "@noucm.es" no debe colarse, de ahi el punto delante del sufijo.
    static boolean emailBelongsToDomain(String email, String dominioInstitucional) {
        if (email == null || !email.contains("@")) {
            return false;
        }
        String dominioCorreo = email.substring(email.indexOf('@') + 1).toLowerCase().trim();
        return dominioCorreo.equals(dominioInstitucional)
                || dominioCorreo.endsWith("." + dominioInstitucional);
    }

    // --- Apoyo ---

    private ExperimentOrganizationLink findLink(Long linkId) {
        return linkRepository.findById(linkId)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.AFILIACION_NO_ENCONTRADA));
    }

    private Experiment findExperiment(Long experimentId) {
        return experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.EXPERIMENTO_NO_ENCONTRADO));
    }

    private User findUser(String supabaseId) {
        return userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private AffiliationDTO toDTO(ExperimentOrganizationLink link) {
        Organization org = link.getOrganization();
        boolean tieneAdmin = adminRepository.existsByOrganizationIdAndStatus(
                org.getId(), OrganizationAdminStatus.ACTIVE);
        return new AffiliationDTO(
                link.getId(),
                link.getExperiment().getId(),
                link.getExperiment().getTitle(),
                org.getId(),
                org.getName(),
                org.isVerified(),
                tieneAdmin,
                link.getStatus(),
                link.getRequestedBy() != null ? link.getRequestedBy().getEmail() : null,
                link.getRequestedAt(),
                link.getDecidedAt());
    }
}
