package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.ConsentAcceptanceDTO;
import com.research.experimentplatform.dto.ConsentVersionDTO;
import com.research.experimentplatform.dto.CurrentConsentDTO;
import com.research.experimentplatform.dto.PublishConsentVersionRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ConflictException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.ConsentAcceptanceRepository;
import com.research.experimentplatform.repository.ConsentDocumentVersionRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.ProtocolVersionRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;

@Service
public class ConsentDocumentService {

    private final ConsentDocumentVersionRepository versionRepository;
    private final ConsentAcceptanceRepository acceptanceRepository;
    private final ExperimentRepository experimentRepository;
    private final ProtocolVersionRepository protocolVersionRepository;
    private final OwnershipChecker ownershipChecker;

    public ConsentDocumentService(ConsentDocumentVersionRepository versionRepository,
                                  ConsentAcceptanceRepository acceptanceRepository,
                                  ExperimentRepository experimentRepository,
                                  ProtocolVersionRepository protocolVersionRepository,
                                  OwnershipChecker ownershipChecker) {
        this.versionRepository = versionRepository;
        this.acceptanceRepository = acceptanceRepository;
        this.experimentRepository = experimentRepository;
        this.protocolVersionRepository = protocolVersionRepository;
        this.ownershipChecker = ownershipChecker;
    }

    @Transactional(readOnly = true)
    public CurrentConsentDTO getCurrent(Long experimentId) {
        return versionRepository.findFirstByExperimentIdAndStatus(experimentId, ConsentVersionStatus.CURRENT)
                .map(this::toCurrentDTO)
                .orElseThrow(() -> new ResourceNotFoundException("This experiment has no published consent document"));
    }

    @Transactional(readOnly = true)
    public List<ConsentVersionDTO> getHistory(Long experimentId, String supabaseId) {
        Experiment experiment = findExperiment(experimentId);
        if (!ownershipChecker.canView(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to view this experiment");
        }
        return versionRepository.findByExperimentIdOrderByVersionNumberDesc(experimentId)
                .stream().map(this::toDTO).toList();
    }

    @Transactional
    public ConsentVersionDTO publish(Long experimentId, PublishConsentVersionRequest request, String supabaseId) {
        Experiment experiment = findExperiment(experimentId);
        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to modify this experiment");
        }
        ProtocolVersion protocolVersion = resolveFrozenProtocolVersion(experimentId, request.protocolVersionId());
        return toDTO(publishInternal(experiment, protocolVersion, request.title(), request.content(), request.changeReason(),
                request.requiresReconsent(), supabaseId));
    }

    /** Keeps the existing experiment editor and MCP write tools compatible with versioned consent. */
    @Transactional
    public void syncFromLegacyEditor(Experiment experiment, String content, String actor) {
        boolean hasPrevious = versionRepository
                .findFirstByExperimentIdOrderByVersionNumberDesc(experiment.getId()).isPresent();
        if (content == null) return;
        if (content.isBlank()) {
            if (hasPrevious) {
                throw new BadRequestException(
                        "A published consent cannot be deleted; publish a new version or close the study");
            }
            return;
        }
        // El editor heredado publica antes de que exista protocolo congelado: se vincula la versión
        // FROZEN vigente cuando la hay y se deja sin vínculo cuando no, como contempla V18. Exigirlo
        // aquí impediría crear un experimento con consentimiento, que nunca puede tener protocolo aún.
        ProtocolVersion protocolVersion = protocolVersionRepository
                .findFirstByProtocolExperimentIdAndStatusOrderByVersionNumberDesc(
                        experiment.getId(), ProtocolVersionStatus.FROZEN)
                .orElse(null);
        publishInternal(experiment, protocolVersion, "Consentimiento informado", content,
                hasPrevious ? "Actualización desde el editor del experimento" : "Versión inicial",
                hasPrevious && experiment.getStatus() == ExperimentStatus.ACTIVE, actor);
    }

    @Transactional(readOnly = true)
    public ConsentDocumentVersion resolveForAcceptance(Experiment experiment, Boolean agreed) {
        return resolveForAcceptance(experiment, agreed, null);
    }

    @Transactional(readOnly = true)
    public ConsentDocumentVersion resolveForAcceptance(Experiment experiment, Boolean agreed,
                                                        Long presentedVersionId) {
        ConsentDocumentVersion current = versionRepository
                .findFirstByExperimentIdAndStatus(experiment.getId(), ConsentVersionStatus.CURRENT)
                .orElse(null);
        boolean consentRequired = current != null
                || (experiment.getConsentText() != null && !experiment.getConsentText().isBlank());
        if (consentRequired && !Boolean.TRUE.equals(agreed)) {
            throw new ForbiddenException("You must agree to the consent form to participate");
        }
        if (consentRequired && current == null) {
            throw new BadRequestException(
                    "The consent text has not been converted to an immutable published version");
        }
        if (current != null && !current.getId().equals(presentedVersionId)) {
            throw new ConflictException(
                    "The consent document changed or its version was not supplied; reload it before accepting");
        }
        return current;
    }

    @Transactional(readOnly = true)
    public ConsentDocumentVersion findCurrentVersion(Long experimentId) {
        return versionRepository.findFirstByExperimentIdAndStatus(experimentId, ConsentVersionStatus.CURRENT)
                .orElse(null);
    }

    @Transactional
    public ConsentAcceptanceDTO recordAcceptance(Enrollment enrollment, ConsentDocumentVersion version) {
        if (version == null) return null;
        if (acceptanceRepository.existsByEnrollmentIdAndConsentVersionId(enrollment.getId(), version.getId())) {
            return acceptanceRepository.findByEnrollmentIdOrderByAcceptedAtDesc(enrollment.getId()).stream()
                    .filter(a -> a.getConsentVersion().getId().equals(version.getId()))
                    .findFirst().map(this::toDTO).orElseThrow();
        }
        ConsentAcceptance acceptance = new ConsentAcceptance();
        acceptance.setEnrollment(enrollment);
        acceptance.setConsentVersion(version);
        acceptance.setMethod(ConsentAcceptanceMethod.PLATFORM_CHECKBOX);
        acceptance.setAcceptedContentSha256(version.getContentSha256());
        acceptance.setAcceptedAt(LocalDateTime.now());
        return toDTO(acceptanceRepository.save(acceptance));
    }

    private ConsentDocumentVersion publishInternal(Experiment experiment, ProtocolVersion protocolVersion,
                                                   String title, String content,
                                                   String changeReason, boolean requiresReconsent,
                                                   String actor) {
        if (experiment.getStatus() == ExperimentStatus.FINISHED) {
            throw new BadRequestException("Consent cannot be changed after the experiment has finished");
        }
        String normalizedContent = content.trim();
        String digest = sha256(normalizedContent);
        ConsentDocumentVersion previous = versionRepository
                .findFirstByExperimentIdOrderByVersionNumberDesc(experiment.getId()).orElse(null);
        if (previous != null && previous.getContentSha256().equals(digest)) {
            throw new BadRequestException("The new consent content is identical to the latest version");
        }
        if (previous != null && (changeReason == null || changeReason.isBlank())) {
            throw new BadRequestException("A change reason is required for a new consent version");
        }
        versionRepository.findFirstByExperimentIdAndStatus(experiment.getId(), ConsentVersionStatus.CURRENT)
                .ifPresent(current -> {
                    current.setStatus(ConsentVersionStatus.SUPERSEDED);
                    versionRepository.save(current);
                });

        ConsentDocumentVersion version = new ConsentDocumentVersion();
        version.setExperiment(experiment);
        version.setProtocolVersion(protocolVersion);
        version.setVersionNumber(previous == null ? 1 : previous.getVersionNumber() + 1);
        version.setTitle(title.trim());
        version.setContent(normalizedContent);
        version.setContentSha256(digest);
        version.setStatus(ConsentVersionStatus.CURRENT);
        version.setChangeReason(normalize(changeReason));
        version.setRequiresReconsent(previous != null && requiresReconsent);
        version.setCreatedBy(actor);
        version.setCreatedAt(LocalDateTime.now());
        version.setPublishedAt(LocalDateTime.now());
        ConsentDocumentVersion saved = versionRepository.save(version);

        // Temporary compatibility field for existing participant UI and MCP clients.
        experiment.setConsentText(normalizedContent);
        experimentRepository.save(experiment);
        return saved;
    }

    private ConsentVersionDTO toDTO(ConsentDocumentVersion version) {
        ProtocolVersion protocolVersion = version.getProtocolVersion();
        return new ConsentVersionDTO(version.getId(), version.getExperiment().getId(),
                protocolVersion == null ? null : protocolVersion.getId(),
                protocolVersion == null ? null : protocolVersion.getVersionNumber(),
                protocolVersion == null ? null : protocolVersion.getTitle(),
                protocolVersion == null ? null : protocolVersion.getStatus(),
                version.getVersionNumber(), version.getTitle(), version.getContent(),
                version.getContentSha256(), version.getStatus(), version.getChangeReason(),
                version.isRequiresReconsent(), version.getCreatedBy(), version.getCreatedAt(),
                version.getPublishedAt(), acceptanceRepository.countByConsentVersionId(version.getId()));
    }

    private CurrentConsentDTO toCurrentDTO(ConsentDocumentVersion version) {
        ProtocolVersion protocolVersion = version.getProtocolVersion();
        return new CurrentConsentDTO(version.getId(), version.getExperiment().getId(),
                protocolVersion == null ? null : protocolVersion.getId(),
                protocolVersion == null ? null : protocolVersion.getVersionNumber(),
                protocolVersion == null ? null : protocolVersion.getTitle(),
                protocolVersion == null ? null : protocolVersion.getStatus(),
                version.getVersionNumber(), version.getTitle(), version.getContent(),
                version.getContentSha256(), version.isRequiresReconsent(), version.getPublishedAt());
    }

    private ConsentAcceptanceDTO toDTO(ConsentAcceptance acceptance) {
        return new ConsentAcceptanceDTO(acceptance.getEnrollment().getId(),
                acceptance.getConsentVersion().getId(), acceptance.getConsentVersion().getVersionNumber(),
                acceptance.getMethod(), acceptance.getAcceptedContentSha256(), acceptance.getAcceptedAt());
    }

    private Experiment findExperiment(Long id) {
        return experimentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
    }

    private ProtocolVersion resolveFrozenProtocolVersion(Long experimentId, Long protocolVersionId) {
        if (protocolVersionId == null) {
            throw new BadRequestException(
                    "A FROZEN protocol version is required before publishing consent");
        }
        ProtocolVersion version = protocolVersionRepository.findById(protocolVersionId)
                .orElseThrow(() -> new BadRequestException("The protocol version does not exist"));
        if (!version.getProtocol().getExperiment().getId().equals(experimentId)) {
            throw new BadRequestException("The protocol version belongs to a different experiment");
        }
        if (version.getStatus() != ProtocolVersionStatus.FROZEN) {
            throw new BadRequestException("Consent must be linked to a FROZEN protocol version");
        }
        return version;
    }

    private static String sha256(String content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
