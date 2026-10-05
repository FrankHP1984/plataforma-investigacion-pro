package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.CreateVerificationRequest;
import com.research.experimentplatform.dto.OrganizationDTO;
import com.research.experimentplatform.dto.VerificationRequestDTO;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.AdminAction;
import com.research.experimentplatform.model.AffiliationStatus;
import com.research.experimentplatform.model.ExperimentAuditAction;
import com.research.experimentplatform.model.ExperimentOrganizationLink;
import com.research.experimentplatform.model.Organization;
import com.research.experimentplatform.model.OrganizationAdmin;
import com.research.experimentplatform.model.OrganizationAdminStatus;
import com.research.experimentplatform.model.OrganizationVerificationDocument;
import com.research.experimentplatform.model.OrganizationVerificationRequest;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.VerificationRequestStatus;
import com.research.experimentplatform.repository.ExperimentOrganizationLinkRepository;
import com.research.experimentplatform.repository.OrganizationAdminRepository;
import com.research.experimentplatform.repository.OrganizationRepository;
import com.research.experimentplatform.repository.OrganizationVerificationDocumentRepository;
import com.research.experimentplatform.repository.OrganizationVerificationRequestRepository;
import com.research.experimentplatform.repository.UserRepository;
import com.research.experimentplatform.validation.ValidationMessages;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;

// Verificacion de entidades: el circuito por el que Epistelaris autoriza a una persona concreta
// a representar a una organizacion. Es la unica via para obtener un OrganizationAdmin ACTIVE, y
// por tanto para aprobar afiliaciones (el sello "Entidad verificada" que ve el participante) y
// para subir el logo de la entidad.
//
// Exige tres pruebas, en este orden de peso:
//   1. Documento firmado por la entidad que acredita a la persona como representante.
//   2. Correo del dominio institucional confirmado con un codigo de un solo uso.
//   3. Revision manual de un ADMIN de Epistelaris, que es quien decide.
// Las dos primeras las aporta el solicitante, en cualquier orden; cuando estan las dos la
// solicitud pasa sola a UNDER_REVIEW y se avisa al equipo de revision.
@Service
public class OrganizationVerificationService {

    static final int CODE_MINUTES_VALID = 30;
    static final int MAX_CODE_ATTEMPTS = 5;
    static final int RESEND_COOLDOWN_SECONDS = 60;
    static final long MAX_DOCUMENT_BYTES = 5L * 1024 * 1024;

    private static final List<VerificationRequestStatus> ESTADOS_VIVOS =
            List.of(VerificationRequestStatus.AWAITING_REQUIREMENTS, VerificationRequestStatus.UNDER_REVIEW);

    private final OrganizationVerificationRequestRepository requestRepository;
    private final OrganizationVerificationDocumentRepository documentRepository;
    private final OrganizationRepository organizationRepository;
    private final OrganizationAdminRepository adminRepository;
    private final ExperimentOrganizationLinkRepository linkRepository;
    private final UserRepository userRepository;
    private final OrganizationVerificationMailService mailService;
    private final AuditService auditService;
    private final AdminAuditService adminAuditService;
    private final SecureRandom random = new SecureRandom();

    public OrganizationVerificationService(OrganizationVerificationRequestRepository requestRepository,
                                           OrganizationVerificationDocumentRepository documentRepository,
                                           OrganizationRepository organizationRepository,
                                           OrganizationAdminRepository adminRepository,
                                           ExperimentOrganizationLinkRepository linkRepository,
                                           UserRepository userRepository,
                                           OrganizationVerificationMailService mailService,
                                           AuditService auditService,
                                           AdminAuditService adminAuditService) {
        this.requestRepository = requestRepository;
        this.documentRepository = documentRepository;
        this.organizationRepository = organizationRepository;
        this.adminRepository = adminRepository;
        this.linkRepository = linkRepository;
        this.userRepository = userRepository;
        this.mailService = mailService;
        this.auditService = auditService;
        this.adminAuditService = adminAuditService;
    }

    // --- Lado del solicitante ---

    @Transactional
    public VerificationRequestDTO createRequest(Long organizationId, CreateVerificationRequest datos,
                                                String supabaseId) {
        Organization organization = findOrganization(organizationId);
        if (organization.isRetired()) {
            throw new BadRequestException(ValidationMessages.ORGANIZACION_RETIRADA);
        }
        User solicitante = findUser(supabaseId);

        String dominio = InstitutionalDomains.domainOf(organization.getWebsite());
        if (dominio == null) {
            throw new BadRequestException(ValidationMessages.VERIFICACION_ORGANIZACION_SIN_WEB);
        }
        String correo = datos.institutionalEmail().trim().toLowerCase();
        if (!InstitutionalDomains.emailBelongsToDomain(correo, dominio)) {
            throw new BadRequestException(ValidationMessages.VERIFICACION_DOMINIO_NO_COINCIDE);
        }
        boolean yaEsRepresentante = adminRepository.existsByOrganizationIdAndUserSupabaseIdAndStatus(
                organizationId, supabaseId, OrganizationAdminStatus.ACTIVE);
        if (yaEsRepresentante) {
            throw new BadRequestException(ValidationMessages.VERIFICACION_YA_ERES_REPRESENTANTE);
        }
        if (requestRepository.existsByOrganizationIdAndUserIdAndStatusIn(
                organizationId, solicitante.getId(), ESTADOS_VIVOS)) {
            throw new BadRequestException(ValidationMessages.VERIFICACION_YA_SOLICITADA);
        }

        OrganizationVerificationRequest solicitud = new OrganizationVerificationRequest(organization, solicitante);
        solicitud.setInstitutionalEmail(correo);
        solicitud.setPosition(datos.position().trim());
        solicitud.setDepartment(blankToNull(datos.department()));
        solicitud.setJustification(datos.justification().trim());
        solicitud.setProfileUrl(blankToNull(datos.profileUrl()));

        boolean enviado = issueCode(solicitud);
        return toDTO(requestRepository.save(solicitud), enviado);
    }

    @Transactional
    public VerificationRequestDTO resendCode(Long requestId, String supabaseId) {
        OrganizationVerificationRequest solicitud = findOwnRequest(requestId, supabaseId);
        requireAwaiting(solicitud);
        if (solicitud.isEmailVerified()) {
            throw new BadRequestException(ValidationMessages.VERIFICACION_CORREO_YA_CONFIRMADO);
        }
        if (solicitud.getEmailCodeSentAt() != null
                && solicitud.getEmailCodeSentAt().plusSeconds(RESEND_COOLDOWN_SECONDS).isAfter(LocalDateTime.now())) {
            throw new BadRequestException(ValidationMessages.VERIFICACION_REENVIO_DEMASIADO_PRONTO);
        }
        boolean enviado = issueCode(solicitud);
        return toDTO(requestRepository.save(solicitud), enviado);
    }

    // noRollbackFor: un codigo incorrecto lanza BadRequest, pero el intento fallido tiene que
    // quedar guardado; si no, el limite de intentos no limitaria nada.
    @Transactional(noRollbackFor = BadRequestException.class)
    public VerificationRequestDTO confirmEmail(Long requestId, String code, String supabaseId) {
        OrganizationVerificationRequest solicitud = findOwnRequest(requestId, supabaseId);
        requireAwaiting(solicitud);
        if (solicitud.isEmailVerified()) {
            throw new BadRequestException(ValidationMessages.VERIFICACION_CORREO_YA_CONFIRMADO);
        }
        if (solicitud.getEmailCodeHash() == null || solicitud.getEmailCodeAttempts() >= MAX_CODE_ATTEMPTS) {
            throw new BadRequestException(ValidationMessages.VERIFICACION_DEMASIADOS_INTENTOS);
        }
        if (solicitud.getEmailCodeExpiresAt() == null || LocalDateTime.now().isAfter(solicitud.getEmailCodeExpiresAt())) {
            throw new BadRequestException(ValidationMessages.VERIFICACION_CODIGO_CADUCADO);
        }

        String recibido = code == null ? "" : code.trim();
        boolean coincide = MessageDigest.isEqual(
                sha256(recibido.getBytes(StandardCharsets.UTF_8)).getBytes(StandardCharsets.US_ASCII),
                solicitud.getEmailCodeHash().getBytes(StandardCharsets.US_ASCII));
        if (!coincide) {
            solicitud.setEmailCodeAttempts(solicitud.getEmailCodeAttempts() + 1);
            requestRepository.save(solicitud);
            throw new BadRequestException(ValidationMessages.VERIFICACION_CODIGO_INCORRECTO);
        }

        solicitud.setEmailVerifiedAt(LocalDateTime.now());
        solicitud.setEmailCodeHash(null);
        solicitud.setEmailCodeExpiresAt(null);
        submitIfComplete(solicitud);
        return toDTO(requestRepository.save(solicitud), null);
    }

    // El documento se puede sustituir mientras la solicitud no haya entrado en revision. Se
    // comprueba la firma del fichero ("%PDF-") en lugar de fiarse del Content-Type del navegador.
    @Transactional
    public VerificationRequestDTO uploadDocument(Long requestId, String filename, byte[] contenido,
                                                 String supabaseId) {
        OrganizationVerificationRequest solicitud = findOwnRequest(requestId, supabaseId);
        requireAwaiting(solicitud);
        if (contenido == null || contenido.length == 0) {
            throw new BadRequestException(ValidationMessages.VERIFICACION_DOCUMENTO_OBLIGATORIO);
        }
        if (contenido.length > MAX_DOCUMENT_BYTES) {
            throw new BadRequestException(ValidationMessages.VERIFICACION_DOCUMENTO_DEMASIADO_GRANDE);
        }
        if (!isPdf(contenido)) {
            throw new BadRequestException(ValidationMessages.VERIFICACION_DOCUMENTO_NO_PDF);
        }

        documentRepository.save(new OrganizationVerificationDocument(solicitud.getId(), "application/pdf", contenido));
        solicitud.setDocumentFilename(sanitizeFilename(filename));
        solicitud.setDocumentSizeBytes((long) contenido.length);
        solicitud.setDocumentSha256(sha256(contenido));
        solicitud.setDocumentUploadedAt(LocalDateTime.now());
        submitIfComplete(solicitud);
        return toDTO(requestRepository.save(solicitud), null);
    }

    @Transactional
    public void withdraw(Long requestId, String supabaseId) {
        OrganizationVerificationRequest solicitud = findOwnRequest(requestId, supabaseId);
        if (!solicitud.getStatus().isLive()) {
            throw new BadRequestException(ValidationMessages.VERIFICACION_NO_EDITABLE);
        }
        solicitud.setStatus(VerificationRequestStatus.WITHDRAWN);
        solicitud.setEmailCodeHash(null);
        requestRepository.save(solicitud);
    }

    public List<VerificationRequestDTO> listMine(String supabaseId) {
        return requestRepository.findByUserSupabaseIdOrderByCreatedAtDesc(supabaseId).stream()
                .map(s -> toDTO(s, null))
                .toList();
    }

    // Organizaciones de las que esta persona es representante activo (logo y afiliaciones).
    public List<OrganizationDTO> listRepresentedOrganizations(String supabaseId) {
        return adminRepository.findByUserSupabaseIdAndStatus(supabaseId, OrganizationAdminStatus.ACTIVE).stream()
                .map(OrganizationAdmin::getOrganization)
                .map(OrganizationService::convertToDTO)
                .toList();
    }

    // --- Lado de Epistelaris (ADMIN) ---

    public List<VerificationRequestDTO> listByStatus(VerificationRequestStatus status) {
        return requestRepository.findByStatusOrderByCreatedAtAsc(status).stream()
                .map(s -> toDTO(s, null))
                .toList();
    }

    public VerificationDocument getDocument(Long requestId) {
        OrganizationVerificationRequest solicitud = findRequest(requestId);
        OrganizationVerificationDocument documento = documentRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.VERIFICACION_SIN_DOCUMENTO));
        String nombre = solicitud.getDocumentFilename() != null ? solicitud.getDocumentFilename() : "documento.pdf";
        return new VerificationDocument(nombre, documento.getContentType(), documento.getData());
    }

    @Transactional
    public VerificationRequestDTO approve(Long requestId, String note, String adminSupabaseId) {
        OrganizationVerificationRequest solicitud = findRequest(requestId);
        if (solicitud.getStatus() != VerificationRequestStatus.UNDER_REVIEW) {
            throw new BadRequestException(ValidationMessages.VERIFICACION_NO_EN_REVISION);
        }
        User revisor = findUser(adminSupabaseId);
        LocalDateTime ahora = LocalDateTime.now();

        solicitud.setStatus(VerificationRequestStatus.APPROVED);
        solicitud.setReviewedBy(revisor);
        solicitud.setReviewedAt(ahora);
        solicitud.setReviewNote(blankToNull(note));

        // Una organizacion dada de alta a mano queda verificada al aprobarse su primer
        // representante: el documento firmado acredita tambien que la entidad existe.
        Organization organization = solicitud.getOrganization();
        if (!organization.isVerified()) {
            organization.setVerified(true);
            organization.setVerifiedAt(ahora);
            organization.setVerifiedBy(revisor);
            organizationRepository.save(organization);
        }

        OrganizationAdmin representante = adminRepository
                .findByOrganizationIdAndUserId(organization.getId(), solicitud.getUser().getId())
                .orElseGet(() -> new OrganizationAdmin(organization, solicitud.getUser(), OrganizationAdminStatus.ACTIVE));
        representante.setStatus(OrganizationAdminStatus.ACTIVE);
        adminRepository.save(representante);

        OrganizationVerificationRequest guardada = requestRepository.save(solicitud);
        adminAuditService.record(revisor, AdminAction.VERIFICATION_APPROVED, AdminAuditService.TARGET_VERIFICATION,
                solicitud.getId(), organization.getName(),
                solicitud.getUser().getEmail() + " pasa a representante", solicitud.getReviewNote());
        mailService.notifyDecision(solicitud.getUser().getEmail(), organization.getName(), true, solicitud.getReviewNote());
        return toDTO(guardada, null);
    }

    @Transactional
    public VerificationRequestDTO reject(Long requestId, String note, String adminSupabaseId) {
        if (note == null || note.isBlank()) {
            throw new BadRequestException(ValidationMessages.VERIFICACION_NOTA_OBLIGATORIA);
        }
        OrganizationVerificationRequest solicitud = findRequest(requestId);
        if (!solicitud.getStatus().isLive()) {
            throw new BadRequestException(ValidationMessages.VERIFICACION_NO_EN_REVISION);
        }
        User revisor = findUser(adminSupabaseId);
        solicitud.setStatus(VerificationRequestStatus.REJECTED);
        solicitud.setReviewedBy(revisor);
        solicitud.setReviewedAt(LocalDateTime.now());
        solicitud.setReviewNote(note.trim());
        solicitud.setEmailCodeHash(null);

        OrganizationVerificationRequest guardada = requestRepository.save(solicitud);
        adminAuditService.record(revisor, AdminAction.VERIFICATION_REJECTED, AdminAuditService.TARGET_VERIFICATION,
                solicitud.getId(), solicitud.getOrganization().getName(),
                "Solicitud de " + solicitud.getUser().getEmail(), solicitud.getReviewNote());
        mailService.notifyDecision(solicitud.getUser().getEmail(), solicitud.getOrganization().getName(),
                false, solicitud.getReviewNote());
        return toDTO(guardada, null);
    }

    @Transactional
    public VerificationRequestDTO revoke(Long requestId, String reason, boolean revokeApprovals,
                                         String adminSupabaseId) {
        OrganizationVerificationRequest solicitud = findRequest(requestId);
        if (solicitud.getStatus() != VerificationRequestStatus.APPROVED) {
            throw new BadRequestException(ValidationMessages.VERIFICACION_NO_APROBADA);
        }
        User revisor = findUser(adminSupabaseId);
        Organization organization = solicitud.getOrganization();
        User representante = solicitud.getUser();

        solicitud.setStatus(VerificationRequestStatus.REVOKED);
        solicitud.setRevokedBy(revisor);
        solicitud.setRevokedAt(LocalDateTime.now());
        solicitud.setRevokeReason(reason.trim());

        adminRepository.findByOrganizationIdAndUserId(organization.getId(), representante.getId())
                .ifPresent(admin -> {
                    admin.setStatus(OrganizationAdminStatus.REVOKED);
                    adminRepository.save(admin);
                });

        if (revokeApprovals) {
            List<ExperimentOrganizationLink> aprobadas = linkRepository.findByOrganizationIdAndDecidedByIdAndStatus(
                    organization.getId(), representante.getId(), AffiliationStatus.APPROVED);
            for (ExperimentOrganizationLink link : aprobadas) {
                link.setStatus(AffiliationStatus.REJECTED);
                link.setDecidedBy(revisor);
                link.setDecidedAt(LocalDateTime.now());
                linkRepository.save(link);
                auditService.record(link.getExperiment(), revisor, ExperimentAuditAction.AFFILIATION_REJECTED,
                        organization.getName(),
                        "Anulada por Epistelaris al revocar la autorizacion del representante que la aprobo");
            }
        }

        OrganizationVerificationRequest guardada = requestRepository.save(solicitud);
        adminAuditService.record(revisor, AdminAction.REPRESENTATIVE_REVOKED, AdminAuditService.TARGET_VERIFICATION,
                solicitud.getId(), organization.getName(),
                representante.getEmail() + (revokeApprovals ? "; afiliaciones aprobadas anuladas" : ""),
                solicitud.getRevokeReason());
        mailService.notifyRevocation(representante.getEmail(), organization.getName(), solicitud.getRevokeReason());
        return toDTO(guardada, null);
    }

    // --- Apoyo ---

    public record VerificationDocument(String filename, String contentType, byte[] data) {
    }

    // Genera un codigo nuevo de 6 cifras, guarda solo su hash y lo envia al correo institucional.
    private boolean issueCode(OrganizationVerificationRequest solicitud) {
        String codigo = String.format("%06d", random.nextInt(1_000_000));
        LocalDateTime ahora = LocalDateTime.now();
        solicitud.setEmailCodeHash(sha256(codigo.getBytes(StandardCharsets.UTF_8)));
        solicitud.setEmailCodeExpiresAt(ahora.plusMinutes(CODE_MINUTES_VALID));
        solicitud.setEmailCodeSentAt(ahora);
        solicitud.setEmailCodeAttempts(0);
        return mailService.sendEmailCode(solicitud.getInstitutionalEmail(),
                solicitud.getOrganization().getName(), codigo, CODE_MINUTES_VALID);
    }

    private void submitIfComplete(OrganizationVerificationRequest solicitud) {
        if (solicitud.getStatus() == VerificationRequestStatus.AWAITING_REQUIREMENTS
                && solicitud.isEmailVerified() && solicitud.hasDocument()) {
            solicitud.setStatus(VerificationRequestStatus.UNDER_REVIEW);
            solicitud.setSubmittedAt(LocalDateTime.now());
            mailService.notifyReviewTeam(solicitud.getOrganization().getName(), solicitud.getUser().getEmail());
        }
    }

    private static void requireAwaiting(OrganizationVerificationRequest solicitud) {
        if (solicitud.getStatus() != VerificationRequestStatus.AWAITING_REQUIREMENTS) {
            throw new BadRequestException(ValidationMessages.VERIFICACION_NO_EDITABLE);
        }
    }

    static boolean isPdf(byte[] contenido) {
        byte[] firma = "%PDF-".getBytes(StandardCharsets.US_ASCII);
        if (contenido.length < firma.length) {
            return false;
        }
        for (int i = 0; i < firma.length; i++) {
            if (contenido[i] != firma[i]) {
                return false;
            }
        }
        return true;
    }

    // El nombre solo se usa para mostrarlo y como nombre de descarga: se quitan rutas y
    // caracteres que podrian romper la cabecera Content-Disposition.
    static String sanitizeFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return "documento.pdf";
        }
        String nombre = filename.replace('\\', '/');
        nombre = nombre.substring(nombre.lastIndexOf('/') + 1);
        nombre = nombre.replaceAll("[\\p{Cntrl}\"]", "").trim();
        if (nombre.length() > 200) {
            nombre = nombre.substring(nombre.length() - 200);
        }
        return nombre.isBlank() ? "documento.pdf" : nombre;
    }

    static String sha256(byte[] datos) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(datos));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    private static String blankToNull(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private OrganizationVerificationRequest findOwnRequest(Long requestId, String supabaseId) {
        OrganizationVerificationRequest solicitud = findRequest(requestId);
        if (!supabaseId.equals(solicitud.getUser().getSupabaseId())) {
            throw new ForbiddenException(ValidationMessages.VERIFICACION_NO_ES_TUYA);
        }
        return solicitud;
    }

    private OrganizationVerificationRequest findRequest(Long requestId) {
        return requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.VERIFICACION_NO_ENCONTRADA));
    }

    private Organization findOrganization(Long organizationId) {
        return organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.ORGANIZACION_NO_ENCONTRADA));
    }

    private User findUser(String supabaseId) {
        return userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private VerificationRequestDTO toDTO(OrganizationVerificationRequest s, Boolean emailSent) {
        Organization org = s.getOrganization();
        User u = s.getUser();
        String nombre = ((u.getFirstName() != null ? u.getFirstName() : "") + " "
                + (u.getLastName() != null ? u.getLastName() : "")).trim();
        return new VerificationRequestDTO(
                s.getId(),
                org.getId(),
                org.getName(),
                org.getWebsite(),
                org.isVerified(),
                nombre.isEmpty() ? null : nombre,
                u.getEmail(),
                s.getInstitutionalEmail(),
                s.getPosition(),
                s.getDepartment(),
                s.getJustification(),
                s.getProfileUrl(),
                s.getStatus(),
                s.getEmailVerifiedAt(),
                s.getDocumentFilename(),
                s.getDocumentSizeBytes(),
                s.getDocumentSha256(),
                s.getDocumentUploadedAt(),
                s.getCreatedAt(),
                s.getSubmittedAt(),
                s.getReviewedBy() != null ? s.getReviewedBy().getEmail() : null,
                s.getReviewedAt(),
                s.getReviewNote(),
                s.getRevokedAt(),
                s.getRevokeReason(),
                emailSent);
    }
}
