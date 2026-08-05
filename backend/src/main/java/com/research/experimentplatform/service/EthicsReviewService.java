package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.EthicsReviewRecordDTO;
import com.research.experimentplatform.dto.EthicsReviewRecordRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.EthicsReviewRecord;
import com.research.experimentplatform.model.EthicsReviewStatus;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ProtocolVersion;
import com.research.experimentplatform.model.ProtocolVersionStatus;
import com.research.experimentplatform.repository.ConsentDocumentVersionRepository;
import com.research.experimentplatform.repository.EthicsReviewRecordRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.ProtocolVersionRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class EthicsReviewService {
    public static final String DISCLAIMER = "Epistelaris solo registra evidencia de una decisión externa; no concede ni certifica aprobación ética.";

    private final EthicsReviewRecordRepository reviewRepository;
    private final ExperimentRepository experimentRepository;
    private final ConsentDocumentVersionRepository consentVersionRepository;
    private final ProtocolVersionRepository protocolVersionRepository;
    private final OwnershipChecker ownershipChecker;

    public EthicsReviewService(EthicsReviewRecordRepository reviewRepository,
                               ExperimentRepository experimentRepository,
                               ConsentDocumentVersionRepository consentVersionRepository,
                               ProtocolVersionRepository protocolVersionRepository,
                               OwnershipChecker ownershipChecker) {
        this.reviewRepository = reviewRepository;
        this.experimentRepository = experimentRepository;
        this.consentVersionRepository = consentVersionRepository;
        this.protocolVersionRepository = protocolVersionRepository;
        this.ownershipChecker = ownershipChecker;
    }

    @Transactional(readOnly = true)
    public List<EthicsReviewRecordDTO> list(Long experimentId, String supabaseId) {
        Experiment experiment = findExperiment(experimentId);
        if (!ownershipChecker.canView(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to view this experiment");
        }
        return reviewRepository.findByExperimentIdOrderByRecordedAtDescIdDesc(experimentId)
                .stream().map(this::toDTO).toList();
    }

    @Transactional
    public EthicsReviewRecordDTO record(Long experimentId, EthicsReviewRecordRequest request,
                                        String supabaseId) {
        Experiment experiment = findExperiment(experimentId);
        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to modify this experiment");
        }
        if (isDecisionClaim(request.status())) {
            ownershipChecker.checkPrincipalInvestigator(experiment, supabaseId);
        }
        ProtocolVersion protocolVersion = resolveProtocolVersion(experimentId, request);
        validate(experimentId, request);

        EthicsReviewRecord record = new EthicsReviewRecord();
        record.setExperiment(experiment);
        record.setProtocolVersion(protocolVersion);
        record.setReviewBody(normalize(request.reviewBody()));
        record.setStatus(request.status());
        record.setExternalReference(normalize(request.externalReference()));
        record.setSubmittedOn(request.submittedOn());
        record.setDecisionOn(request.decisionOn());
        record.setExpiresOn(request.expiresOn());
        record.setApprovedConsentVersionNumber(request.approvedConsentVersionNumber());
        record.setJustification(normalize(request.justification()));
        record.setNotes(normalize(request.notes()));
        record.setEvidenceReference(normalize(request.evidenceReference()));
        record.setRecordedBy(supabaseId);
        return toDTO(reviewRepository.save(record));
    }

    private void validate(Long experimentId, EthicsReviewRecordRequest request) {
        LocalDate today = LocalDate.now();
        if (future(request.submittedOn(), today) || future(request.decisionOn(), today)) {
            throw new BadRequestException("Submission and decision dates cannot be in the future");
        }
        if (request.submittedOn() != null && request.decisionOn() != null
                && request.decisionOn().isBefore(request.submittedOn())) {
            throw new BadRequestException("Decision date cannot be before submission date");
        }
        if (request.decisionOn() != null && request.expiresOn() != null
                && request.expiresOn().isBefore(request.decisionOn())) {
            throw new BadRequestException("Expiration date cannot be before decision date");
        }

        switch (request.status()) {
            case NOT_REQUIRED_JUSTIFIED -> {
                require(request.justification(), "A justification is required when ethics review is recorded as not required");
                reject(request.approvedConsentVersionNumber() != null,
                        "A consent version cannot be approved when ethics review is not required");
            }
            case PENDING -> {
                require(request.reviewBody(), "The reviewing body or committee is required for a pending review");
                reject(request.submittedOn() == null, "Submission date is required for a pending review");
                reject(request.decisionOn() != null || request.expiresOn() != null,
                        "A pending review cannot contain decision or expiration dates");
                reject(request.approvedConsentVersionNumber() != null,
                        "A pending review cannot approve a consent version");
            }
            case APPROVED, APPROVED_WITH_CONDITIONS, REJECTED, EXPIRED -> validateDecision(request, today);
        }

        if (request.status() == EthicsReviewStatus.APPROVED_WITH_CONDITIONS
                && blank(request.justification()) && blank(request.notes())) {
            throw new BadRequestException("Approved conditions must be described in justification or notes");
        }
        if ((request.status() == EthicsReviewStatus.REJECTED || request.status() == EthicsReviewStatus.EXPIRED)
                && request.approvedConsentVersionNumber() != null) {
            throw new BadRequestException("Rejected or expired reviews cannot approve a consent version");
        }
        if ((request.status() == EthicsReviewStatus.APPROVED
                || request.status() == EthicsReviewStatus.APPROVED_WITH_CONDITIONS)
                && request.expiresOn() != null && request.expiresOn().isBefore(today)) {
            throw new BadRequestException("An approval whose expiration date has passed must be recorded as EXPIRED");
        }
        if (request.status() == EthicsReviewStatus.EXPIRED) {
            reject(request.expiresOn() == null, "Expiration date is required for an expired review");
            reject(request.expiresOn() != null && request.expiresOn().isAfter(today),
                    "An expired review cannot have a future expiration date");
        }
        if (request.status() == EthicsReviewStatus.REJECTED && request.expiresOn() != null) {
            throw new BadRequestException("A rejected decision cannot have an expiration date");
        }
        if (request.approvedConsentVersionNumber() != null
                && !consentVersionRepository.existsByExperimentIdAndVersionNumber(
                experimentId, request.approvedConsentVersionNumber())) {
            throw new BadRequestException("The approved consent version does not exist in this experiment");
        }
    }

    private ProtocolVersion resolveProtocolVersion(
            Long experimentId, EthicsReviewRecordRequest request) {
        boolean required = request.status() != EthicsReviewStatus.PENDING;
        if (request.protocolVersionId() == null) {
            if (required) {
                throw new BadRequestException(
                        "A FROZEN protocol version is required for an ethics decision");
            }
            return null;
        }
        ProtocolVersion version = protocolVersionRepository
                .findById(request.protocolVersionId())
                .orElseThrow(() -> new BadRequestException("The protocol version does not exist"));
        if (!version.getProtocol().getExperiment().getId().equals(experimentId)) {
            throw new BadRequestException("The protocol version belongs to a different experiment");
        }
        if (version.getStatus() != ProtocolVersionStatus.FROZEN) {
            throw new BadRequestException("Ethics records can only reference a FROZEN protocol version");
        }
        return version;
    }

    private static void validateDecision(EthicsReviewRecordRequest request, LocalDate today) {
        require(request.reviewBody(), "The reviewing body or committee is required for an external decision");
        require(request.externalReference(), "The external decision reference is required");
        require(request.evidenceReference(), "A document URI or evidence reference is required for an external decision");
        reject(request.decisionOn() == null, "Decision date is required for an external decision");
        reject(request.decisionOn() != null && request.decisionOn().isAfter(today),
                "Decision date cannot be in the future");
    }

    private Experiment findExperiment(Long experimentId) {
        return experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
    }

    private EthicsReviewRecordDTO toDTO(EthicsReviewRecord record) {
        ProtocolVersion protocolVersion = record.getProtocolVersion();
        return new EthicsReviewRecordDTO(record.getId(), record.getExperiment().getId(),
                protocolVersion == null ? null : protocolVersion.getId(),
                protocolVersion == null ? null : protocolVersion.getVersionNumber(),
                protocolVersion == null ? null : protocolVersion.getTitle(),
                protocolVersion == null ? null : protocolVersion.getStatus(),
                record.getReviewBody(), record.getStatus(), record.getExternalReference(),
                record.getSubmittedOn(), record.getDecisionOn(), record.getExpiresOn(),
                record.getApprovedConsentVersionNumber(), record.getJustification(), record.getNotes(),
                record.getEvidenceReference(), record.getRecordedBy(), record.getRecordedAt(),
                isDecisionClaim(record.getStatus()), DISCLAIMER);
    }

    private static boolean isDecisionClaim(EthicsReviewStatus status) {
        return status != EthicsReviewStatus.PENDING;
    }

    private static boolean future(LocalDate value, LocalDate today) {
        return value != null && value.isAfter(today);
    }

    private static void require(String value, String message) {
        if (blank(value)) throw new BadRequestException(message);
    }

    private static void reject(boolean condition, String message) {
        if (condition) throw new BadRequestException(message);
    }

    private static String normalize(String value) {
        return blank(value) ? null : value.trim();
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
