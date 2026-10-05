package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.AdminOrganizationDTO;
import com.research.experimentplatform.dto.AdminUpdateOrganizationRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.AdminAction;
import com.research.experimentplatform.model.AffiliationStatus;
import com.research.experimentplatform.model.ExperimentOrganizationLink;
import com.research.experimentplatform.model.Organization;
import com.research.experimentplatform.model.OrganizationAdmin;
import com.research.experimentplatform.model.OrganizationAdminStatus;
import com.research.experimentplatform.model.OrganizationLogo;
import com.research.experimentplatform.model.OrganizationVerificationRequest;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.VerificationRequestStatus;
import com.research.experimentplatform.repository.ExperimentOrganizationLinkRepository;
import com.research.experimentplatform.repository.OrganizationAdminRepository;
import com.research.experimentplatform.repository.OrganizationLogoRepository;
import com.research.experimentplatform.repository.OrganizationRepository;
import com.research.experimentplatform.repository.OrganizationVerificationRequestRepository;
import com.research.experimentplatform.repository.UserRepository;
import com.research.experimentplatform.validation.ValidationMessages;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

// Gestion del catalogo de organizaciones desde el panel de administracion.
//
//   - Corregir: nombre, tipo, web, pais, ROR, jerarquia y la marca de verificada. La web importa
//     especialmente: la verificacion de entidades compara el dominio del correo con ella.
//   - Fusionar un duplicado en la organizacion que se conserva: traslada afiliaciones,
//     representantes, solicitudes de verificacion, suborganizaciones y logo, y retira el duplicado.
//   - Retirar una organizacion falsa: sale del buscador, pierde la verificacion (y con ella el
//     sello en sus estudios) y sus representantes pierden la autorizacion.
//
// Nada se borra: una organizacion retirada sigue existiendo para que el historial de
// afiliaciones y el registro de administracion la puedan nombrar.
@Service
public class AdminOrganizationService {

    private static final List<AffiliationStatus> AFILIACIONES_VIGENTES =
            List.of(AffiliationStatus.PENDING_APPROVAL, AffiliationStatus.APPROVED);

    private final OrganizationRepository organizationRepository;
    private final ExperimentOrganizationLinkRepository linkRepository;
    private final OrganizationAdminRepository adminRepository;
    private final OrganizationVerificationRequestRepository requestRepository;
    private final OrganizationLogoRepository logoRepository;
    private final UserRepository userRepository;
    private final AdminAuditService auditService;

    public AdminOrganizationService(OrganizationRepository organizationRepository,
                                    ExperimentOrganizationLinkRepository linkRepository,
                                    OrganizationAdminRepository adminRepository,
                                    OrganizationVerificationRequestRepository requestRepository,
                                    OrganizationLogoRepository logoRepository,
                                    UserRepository userRepository,
                                    AdminAuditService auditService) {
        this.organizationRepository = organizationRepository;
        this.linkRepository = linkRepository;
        this.adminRepository = adminRepository;
        this.requestRepository = requestRepository;
        this.logoRepository = logoRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    // A diferencia del catalogo publico, incluye las retiradas.
    public Page<AdminOrganizationDTO> search(String query, Pageable pageable) {
        Page<Organization> page = (query == null || query.isBlank())
                ? organizationRepository.findAll(pageable)
                : organizationRepository.findByNameContainingIgnoreCase(query.trim(), pageable);
        return page.map(this::toDTO);
    }

    @Transactional
    public AdminOrganizationDTO update(Long organizationId, AdminUpdateOrganizationRequest datos, String adminSupabaseId) {
        User admin = findAdmin(adminSupabaseId);
        Organization org = findOrganization(organizationId);
        if (org.isRetired()) {
            throw new BadRequestException(ValidationMessages.ADMIN_ORGANIZACION_RETIRADA_NO_EDITABLE);
        }

        List<String> cambios = new ArrayList<>();
        String nombre = datos.name().trim();
        if (!nombre.equals(org.getName())) {
            cambios.add("nombre: \"" + org.getName() + "\" -> \"" + nombre + "\"");
            org.setName(nombre);
        }
        if (datos.type() != org.getType()) {
            cambios.add("tipo: " + org.getType() + " -> " + datos.type());
            org.setType(datos.type());
        }
        String web = blankToNull(datos.website());
        if (!Objects.equals(web, org.getWebsite())) {
            cambios.add("web: " + org.getWebsite() + " -> " + web);
            org.setWebsite(web);
        }
        String pais = blankToNull(datos.countryCode());
        pais = pais != null ? pais.toUpperCase() : null;
        if (!Objects.equals(pais, org.getCountryCode())) {
            cambios.add("país: " + org.getCountryCode() + " -> " + pais);
            org.setCountryCode(pais);
        }
        String ror = blankToNull(datos.rorId());
        if (!Objects.equals(ror, org.getRorId())) {
            if (ror != null) {
                Optional<Organization> otra = organizationRepository.findByRorId(ror);
                if (otra.isPresent() && !otra.get().getId().equals(org.getId())) {
                    throw new BadRequestException(ValidationMessages.ADMIN_ROR_DUPLICADO);
                }
            }
            cambios.add("ROR: " + org.getRorId() + " -> " + ror);
            org.setRorId(ror);
        }
        Long padreActual = org.getParentOrganization() != null ? org.getParentOrganization().getId() : null;
        if (!Objects.equals(datos.parentOrganizationId(), padreActual)) {
            Organization padre = datos.parentOrganizationId() == null ? null : findOrganization(datos.parentOrganizationId());
            if (padre != null && createsCycle(org, padre)) {
                throw new BadRequestException(ValidationMessages.ADMIN_JERARQUIA_CICLICA);
            }
            cambios.add("organización padre: " + nameOf(org.getParentOrganization()) + " -> " + nameOf(padre));
            org.setParentOrganization(padre);
        }
        if (datos.verified() != org.isVerified()) {
            cambios.add(datos.verified() ? "marcada como verificada" : "verificación retirada");
            org.setVerified(datos.verified());
            org.setVerifiedAt(datos.verified() ? LocalDateTime.now() : null);
            org.setVerifiedBy(datos.verified() ? admin : null);
        }

        if (cambios.isEmpty()) {
            return toDTO(org);
        }
        Organization guardada = organizationRepository.save(org);
        auditService.record(admin, AdminAction.ORGANIZATION_UPDATED, AdminAuditService.TARGET_ORGANIZATION,
                org.getId(), org.getName(), String.join("; ", cambios), datos.reason().trim());
        return toDTO(guardada);
    }

    @Transactional
    public AdminOrganizationDTO merge(Long duplicateId, Long targetId, String reason, String adminSupabaseId) {
        User admin = findAdmin(adminSupabaseId);
        if (duplicateId.equals(targetId)) {
            throw new BadRequestException(ValidationMessages.ADMIN_FUSION_MISMA_ORGANIZACION);
        }
        Organization duplicado = findOrganization(duplicateId);
        Organization destino = findOrganization(targetId);
        if (duplicado.isRetired() || destino.isRetired()) {
            throw new BadRequestException(ValidationMessages.ADMIN_ORGANIZACION_RETIRADA_NO_EDITABLE);
        }
        LocalDateTime ahora = LocalDateTime.now();

        // 1. Afiliaciones. Si el estudio ya tiene una vigente con el destino, la del duplicado
        // sobra y se retira; si no, se traslada tal cual (con su estado y su aprobacion).
        int afiliaciones = 0;
        for (ExperimentOrganizationLink link : linkRepository.findByOrganizationId(duplicateId)) {
            boolean vigente = AFILIACIONES_VIGENTES.contains(link.getStatus());
            boolean destinoYaVigente = vigente && !linkRepository.findByExperimentIdAndOrganizationIdAndStatusIn(
                    link.getExperiment().getId(), targetId, AFILIACIONES_VIGENTES).isEmpty();
            if (destinoYaVigente) {
                link.setStatus(AffiliationStatus.WITHDRAWN);
                link.setDecidedBy(admin);
                link.setDecidedAt(ahora);
            } else {
                link.setOrganization(destino);
                afiliaciones++;
            }
            linkRepository.saveAndFlush(link);
        }

        // 2. Representantes. Si la persona ya lo es del destino, se conserva el estado mas
        // favorable (ACTIVE gana) y sobra la fila del duplicado.
        int representantes = 0;
        for (OrganizationAdmin rep : adminRepository.findByOrganizationId(duplicateId)) {
            Optional<OrganizationAdmin> enDestino =
                    adminRepository.findByOrganizationIdAndUserId(targetId, rep.getUser().getId());
            if (enDestino.isPresent()) {
                if (rep.isActive() && !enDestino.get().isActive()) {
                    enDestino.get().setStatus(OrganizationAdminStatus.ACTIVE);
                    adminRepository.save(enDestino.get());
                }
                adminRepository.delete(rep);
                adminRepository.flush();
            } else {
                rep.setOrganization(destino);
                adminRepository.saveAndFlush(rep);
                representantes++;
            }
        }

        // 3. Solicitudes de verificacion. Solo puede haber una viva por persona y organizacion.
        for (OrganizationVerificationRequest solicitud : requestRepository.findByOrganizationId(duplicateId)) {
            boolean choca = solicitud.getStatus().isLive() && requestRepository.existsByOrganizationIdAndUserIdAndStatusIn(
                    targetId, solicitud.getUser().getId(),
                    List.of(VerificationRequestStatus.AWAITING_REQUIREMENTS, VerificationRequestStatus.UNDER_REVIEW));
            if (choca) {
                solicitud.setStatus(VerificationRequestStatus.WITHDRAWN);
                solicitud.setEmailCodeHash(null);
            } else {
                solicitud.setOrganization(destino);
            }
            requestRepository.saveAndFlush(solicitud);
        }

        // 4. Suborganizaciones.
        for (Organization hija : organizationRepository.findByParentOrganizationId(duplicateId)) {
            if (!hija.getId().equals(targetId)) {
                hija.setParentOrganization(destino);
                organizationRepository.save(hija);
            }
        }
        if (destino.getParentOrganization() != null && destino.getParentOrganization().getId().equals(duplicateId)) {
            destino.setParentOrganization(duplicado.getParentOrganization());
        }

        // 5. Logo: se conserva el del destino; si no tiene, pasa el del duplicado.
        Optional<OrganizationLogo> logo = logoRepository.findById(duplicateId);
        if (logo.isPresent()) {
            if (!logoRepository.existsById(targetId)) {
                logoRepository.save(new OrganizationLogo(targetId, logo.get().getContentType(), logo.get().getData()));
                destino.setLogoUpdatedAt(ahora);
            }
            logoRepository.delete(logo.get());
        }

        // 6. Identidad: el destino hereda la verificacion y el ROR si no los tenia.
        if (duplicado.isVerified() && !destino.isVerified()) {
            destino.setVerified(true);
            destino.setVerifiedAt(ahora);
            destino.setVerifiedBy(admin);
        }
        String ror = duplicado.getRorId();
        duplicado.setRorId(null);
        duplicado.setVerified(false);
        duplicado.setLogoUpdatedAt(null);
        duplicado.setRetiredAt(ahora);
        duplicado.setRetiredReason(truncate("Fusionada en \"" + destino.getName() + "\": " + reason.trim(), 500));
        duplicado.setMergedInto(destino);
        organizationRepository.saveAndFlush(duplicado);
        if (ror != null && destino.getRorId() == null) {
            destino.setRorId(ror);
        }
        Organization guardada = organizationRepository.save(destino);

        auditService.record(admin, AdminAction.ORGANIZATION_MERGED, AdminAuditService.TARGET_ORGANIZATION,
                duplicateId, duplicado.getName(),
                "Fusionada en \"" + destino.getName() + "\" (id " + targetId + "): " + afiliaciones
                        + " afiliaciones y " + representantes + " representantes trasladados",
                reason.trim());
        return toDTO(guardada);
    }

    @Transactional
    public AdminOrganizationDTO retire(Long organizationId, String reason, String adminSupabaseId) {
        User admin = findAdmin(adminSupabaseId);
        Organization org = findOrganization(organizationId);
        if (org.isRetired()) {
            throw new BadRequestException(ValidationMessages.ADMIN_ORGANIZACION_RETIRADA_NO_EDITABLE);
        }
        LocalDateTime ahora = LocalDateTime.now();

        // Sus representantes dejan de serlo y las solicitudes en curso se rechazan.
        int revocados = 0;
        for (OrganizationAdmin rep : adminRepository.findByOrganizationId(organizationId)) {
            if (rep.getStatus() != OrganizationAdminStatus.REVOKED) {
                rep.setStatus(OrganizationAdminStatus.REVOKED);
                adminRepository.save(rep);
                revocados++;
            }
        }
        for (OrganizationVerificationRequest solicitud : requestRepository.findByOrganizationId(organizationId)) {
            if (solicitud.getStatus().isLive()) {
                solicitud.setStatus(VerificationRequestStatus.REJECTED);
                solicitud.setReviewedBy(admin);
                solicitud.setReviewedAt(ahora);
                solicitud.setReviewNote("La organización se ha retirado del catálogo.");
                solicitud.setEmailCodeHash(null);
                requestRepository.save(solicitud);
            } else if (solicitud.getStatus() == VerificationRequestStatus.APPROVED) {
                solicitud.setStatus(VerificationRequestStatus.REVOKED);
                solicitud.setRevokedBy(admin);
                solicitud.setRevokedAt(ahora);
                solicitud.setRevokeReason("La organización se ha retirado del catálogo: " + reason.trim());
                requestRepository.save(solicitud);
            }
        }
        // Las afiliaciones pendientes ya no las puede resolver nadie. Las aprobadas se conservan
        // como historial, pero sin verificacion la organizacion deja de dar el sello.
        for (ExperimentOrganizationLink link : linkRepository.findByOrganizationId(organizationId)) {
            if (link.getStatus() == AffiliationStatus.PENDING_APPROVAL) {
                link.setStatus(AffiliationStatus.REJECTED);
                link.setDecidedBy(admin);
                link.setDecidedAt(ahora);
                linkRepository.save(link);
            }
        }

        org.setVerified(false);
        org.setRetiredAt(ahora);
        org.setRetiredReason(truncate(reason.trim(), 500));
        Organization guardada = organizationRepository.save(org);
        auditService.record(admin, AdminAction.ORGANIZATION_RETIRED, AdminAuditService.TARGET_ORGANIZATION,
                org.getId(), org.getName(), revocados + " representantes perdieron la autorización", reason.trim());
        return toDTO(guardada);
    }

    // --- Apoyo ---

    // Recorre los padres del candidato: si alguno es la propia organizacion, habria un ciclo.
    private static boolean createsCycle(Organization org, Organization nuevoPadre) {
        Organization actual = nuevoPadre;
        int pasos = 0;
        while (actual != null && pasos++ < 50) {
            if (actual.getId().equals(org.getId())) {
                return true;
            }
            actual = actual.getParentOrganization();
        }
        return false;
    }

    private static String nameOf(Organization org) {
        return org == null ? "ninguna" : org.getName();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    private Organization findOrganization(Long id) {
        return organizationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.ORGANIZACION_NO_ENCONTRADA));
    }

    private User findAdmin(String supabaseId) {
        return userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.ADMIN_USUARIO_NO_ENCONTRADO));
    }

    private AdminOrganizationDTO toDTO(Organization o) {
        return new AdminOrganizationDTO(
                o.getId(), o.getName(), o.getType(), o.getRorId(),
                o.getParentOrganization() != null ? o.getParentOrganization().getId() : null,
                o.getParentOrganization() != null ? o.getParentOrganization().getName() : null,
                o.getCountryCode(), o.getWebsite(), o.isVerified(), o.getLogoUpdatedAt(),
                o.getCreatedBy() != null ? o.getCreatedBy().getEmail() : null,
                o.getCreatedAt(), o.getRetiredAt(), o.getRetiredReason(),
                o.getMergedInto() != null ? o.getMergedInto().getId() : null,
                o.getMergedInto() != null ? o.getMergedInto().getName() : null,
                adminRepository.countByOrganizationIdAndStatus(o.getId(), OrganizationAdminStatus.ACTIVE),
                linkRepository.countByOrganizationIdAndStatus(o.getId(), AffiliationStatus.APPROVED));
    }
}
