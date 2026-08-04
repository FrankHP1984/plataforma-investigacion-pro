package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.ExperimentIdentificationDTO;
import com.research.experimentplatform.dto.ExperimentIdentificationRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class ExperimentIdentificationService {

    private final ExperimentRepository experimentRepository;
    private final OwnershipChecker ownershipChecker;

    public ExperimentIdentificationService(ExperimentRepository experimentRepository,
                                           OwnershipChecker ownershipChecker) {
        this.experimentRepository = experimentRepository;
        this.ownershipChecker = ownershipChecker;
    }

    @Transactional(readOnly = true)
    public ExperimentIdentificationDTO get(Long experimentId, String supabaseId) {
        Experiment experiment = findExperiment(experimentId);
        if (!ownershipChecker.canView(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to view this experiment");
        }
        return toDTO(experiment);
    }

    @Transactional
    public ExperimentIdentificationDTO update(Long experimentId, ExperimentIdentificationRequest request,
                                              String supabaseId) {
        Experiment experiment = findExperiment(experimentId);
        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to modify this experiment");
        }
        if (experiment.getStatus() != ExperimentStatus.DRAFT) {
            throw new BadRequestException(
                    "Identification can only be edited while the experiment is in DRAFT; later changes require a protocol amendment");
        }

        experiment.setProtocolIdentifier(normalize(request.protocolIdentifier()));
        experiment.setAcronym(normalize(request.acronym()));
        experiment.setPublicTitle(request.publicTitle().trim());
        experiment.setScientificTitle(request.scientificTitle().trim());
        experiment.setBriefSummary(request.briefSummary().trim());
        return toDTO(experimentRepository.save(experiment));
    }

    private Experiment findExperiment(Long id) {
        return experimentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
    }

    private ExperimentIdentificationDTO toDTO(Experiment experiment) {
        List<String> missing = new ArrayList<>();
        if (blank(experiment.getPublicTitle())) missing.add("publicTitle");
        if (blank(experiment.getScientificTitle())) missing.add("scientificTitle");
        if (blank(experiment.getBriefSummary())) missing.add("briefSummary");

        return new ExperimentIdentificationDTO(
                experiment.getId(),
                "EPI-" + experiment.getId(),
                experiment.getProtocolIdentifier(),
                experiment.getAcronym(),
                experiment.getPublicTitle(),
                experiment.getScientificTitle(),
                experiment.getBriefSummary(),
                experiment.getUpdatedAt(),
                missing.isEmpty(),
                List.copyOf(missing));
    }

    private static String normalize(String value) {
        return blank(value) ? null : value.trim();
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
