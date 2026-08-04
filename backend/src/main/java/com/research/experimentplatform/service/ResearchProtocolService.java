package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.*;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ConflictException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.ProtocolVersionRepository;
import com.research.experimentplatform.repository.ResearchProtocolRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ResearchProtocolService {

    private final ResearchProtocolRepository protocolRepository;
    private final ProtocolVersionRepository versionRepository;
    private final ExperimentRepository experimentRepository;
    private final OwnershipChecker ownershipChecker;
    private final ObjectMapper objectMapper;

    public ResearchProtocolService(ResearchProtocolRepository protocolRepository,
                                   ProtocolVersionRepository versionRepository,
                                   ExperimentRepository experimentRepository,
                                   OwnershipChecker ownershipChecker,
                                   ObjectMapper objectMapper) {
        this.protocolRepository = protocolRepository;
        this.versionRepository = versionRepository;
        this.experimentRepository = experimentRepository;
        this.ownershipChecker = ownershipChecker;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public ResearchProtocolDTO get(Long experimentId, String supabaseId) {
        Experiment experiment = findExperiment(experimentId);
        requireView(experiment, supabaseId);
        ResearchProtocol protocol = protocolRepository.findByExperimentId(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Research protocol not found"));
        return toDTO(protocol);
    }

    @Transactional
    public ResearchProtocolDTO create(Long experimentId, CreateProtocolRequest request, String supabaseId) {
        Experiment experiment = findExperiment(experimentId);
        requireModify(experiment, supabaseId);
        if (protocolRepository.existsByExperimentId(experimentId)) {
            throw new ConflictException("This experiment already has a research protocol");
        }
        validateContent(request.summary(), request.structuredContent());

        ResearchProtocol protocol = new ResearchProtocol();
        protocol.setExperiment(experiment);
        protocol.setCreatedBy(supabaseId);
        protocol = protocolRepository.save(protocol);

        ProtocolVersion version = new ProtocolVersion();
        version.setProtocol(protocol);
        version.setVersionNumber(1);
        version.setStatus(ProtocolVersionStatus.DRAFT);
        version.setTitle(request.title().trim());
        version.setSummary(normalize(request.summary()));
        version.setStructuredContent(serialize(request.structuredContent()));
        version.setCreatedBy(supabaseId);
        versionRepository.save(version);
        return toDTO(protocol);
    }

    @Transactional
    public ProtocolVersionDTO updateDraft(Long experimentId, Long versionId,
                                          UpdateProtocolDraftRequest request, String supabaseId) {
        ProtocolVersion version = findVersionForUpdate(experimentId, versionId);
        requireModify(version.getProtocol().getExperiment(), supabaseId);
        requireDraft(version);
        validateContent(request.summary(), request.structuredContent());

        version.setTitle(request.title().trim());
        version.setSummary(normalize(request.summary()));
        version.setStructuredContent(serialize(request.structuredContent()));
        return toDTO(versionRepository.save(version));
    }

    @Transactional
    public ProtocolVersionDTO freeze(Long experimentId, Long versionId, String supabaseId) {
        ProtocolVersion version = findVersionForUpdate(experimentId, versionId);
        ownershipChecker.checkPrincipalInvestigator(version.getProtocol().getExperiment(), supabaseId);
        requireDraft(version);
        validateStoredContent(version);

        ProtocolVersion base = version.getBaseVersion();
        if (base != null) {
            base = versionRepository.findByIdForUpdate(base.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Base protocol version not found"));
            if (base.getStatus() != ProtocolVersionStatus.FROZEN) {
                throw new ConflictException("The base version is no longer the frozen current protocol");
            }
            base.setStatus(ProtocolVersionStatus.SUPERSEDED);
            // Flush this transition before making the amendment FROZEN so the unique current-version
            // index cannot be violated by an arbitrary Hibernate update order.
            versionRepository.saveAndFlush(base);
        }

        version.setStatus(ProtocolVersionStatus.FROZEN);
        version.setFrozenBy(supabaseId);
        version.setFrozenAt(LocalDateTime.now());
        return toDTO(versionRepository.save(version));
    }

    @Transactional
    public ProtocolVersionDTO createAmendment(Long experimentId,
                                              CreateProtocolAmendmentRequest request,
                                              String supabaseId) {
        ProtocolVersion base = findVersionForUpdate(experimentId, request.baseVersionId());
        requireModify(base.getProtocol().getExperiment(), supabaseId);
        if (base.getStatus() != ProtocolVersionStatus.FROZEN) {
            throw new BadRequestException("An amendment must be based on the current FROZEN protocol version");
        }
        if (versionRepository.existsByProtocolIdAndStatus(base.getProtocol().getId(), ProtocolVersionStatus.DRAFT)) {
            throw new ConflictException("The protocol already has an amendment in DRAFT");
        }

        int nextNumber = versionRepository.findFirstByProtocolIdOrderByVersionNumberDesc(base.getProtocol().getId())
                .map(existing -> existing.getVersionNumber() + 1)
                .orElseThrow(() -> new ResourceNotFoundException("Protocol version history not found"));

        ProtocolVersion amendment = new ProtocolVersion();
        amendment.setProtocol(base.getProtocol());
        amendment.setVersionNumber(nextNumber);
        amendment.setBaseVersion(base);
        amendment.setStatus(ProtocolVersionStatus.DRAFT);
        amendment.setTitle(normalize(request.title()) == null ? base.getTitle() : request.title().trim());
        amendment.setSummary(request.summary() == null ? base.getSummary() : normalize(request.summary()));
        amendment.setStructuredContent(request.structuredContent() == null
                ? base.getStructuredContent() : serialize(request.structuredContent()));
        amendment.setAmendmentReason(request.reason().trim());
        amendment.setCreatedBy(supabaseId);
        validateStoredContent(amendment);
        return toDTO(versionRepository.save(amendment));
    }

    private ResearchProtocolDTO toDTO(ResearchProtocol protocol) {
        List<ProtocolVersionDTO> versions = versionRepository
                .findByProtocolIdOrderByVersionNumberDesc(protocol.getId()).stream()
                .map(this::toDTO)
                .toList();
        return new ResearchProtocolDTO(protocol.getId(), protocol.getExperiment().getId(),
                protocol.getCreatedBy(), protocol.getCreatedAt(), versions);
    }

    private ProtocolVersionDTO toDTO(ProtocolVersion version) {
        return new ProtocolVersionDTO(version.getId(), version.getVersionNumber(),
                version.getBaseVersion() == null ? null : version.getBaseVersion().getId(),
                version.getStatus(), version.getTitle(), version.getSummary(),
                deserialize(version.getStructuredContent()), version.getAmendmentReason(),
                version.getCreatedBy(), version.getCreatedAt(), version.getUpdatedAt(),
                version.getFrozenBy(), version.getFrozenAt());
    }

    private ProtocolVersion findVersionForUpdate(Long experimentId, Long versionId) {
        ProtocolVersion version = versionRepository.findByIdForUpdate(versionId)
                .orElseThrow(() -> new ResourceNotFoundException("Protocol version not found"));
        if (!version.getProtocol().getExperiment().getId().equals(experimentId)) {
            throw new ResourceNotFoundException("Protocol version not found for this experiment");
        }
        return version;
    }

    private Experiment findExperiment(Long experimentId) {
        return experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
    }

    private void requireView(Experiment experiment, String supabaseId) {
        if (!ownershipChecker.canView(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to view this experiment protocol");
        }
    }

    private void requireModify(Experiment experiment, String supabaseId) {
        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to modify this experiment protocol");
        }
    }

    private static void requireDraft(ProtocolVersion version) {
        if (version.getStatus() != ProtocolVersionStatus.DRAFT) {
            throw new ConflictException("Frozen or superseded protocol versions are immutable");
        }
    }

    private void validateStoredContent(ProtocolVersion version) {
        validateContent(version.getSummary(), deserialize(version.getStructuredContent()));
    }

    private static void validateContent(String summary, JsonNode structuredContent) {
        if ((summary == null || summary.isBlank()) && structuredContent == null) {
            throw new BadRequestException("A protocol version requires a summary or structured content");
        }
        if (structuredContent != null && !structuredContent.isObject()) {
            throw new BadRequestException("structuredContent must be a JSON object");
        }
    }

    private String serialize(JsonNode value) {
        return value == null ? null : objectMapper.writeValueAsString(value);
    }

    private JsonNode deserialize(String value) {
        return value == null ? null : objectMapper.readTree(value);
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
