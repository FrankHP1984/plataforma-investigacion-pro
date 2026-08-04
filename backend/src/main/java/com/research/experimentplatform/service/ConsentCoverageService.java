package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.ConsentCoverageDTO;
import com.research.experimentplatform.dto.ConsentEnrollmentStatusDTO;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.ConsentAcceptance;
import com.research.experimentplatform.model.ConsentDocumentVersion;
import com.research.experimentplatform.model.ConsentVersionStatus;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.repository.ConsentAcceptanceRepository;
import com.research.experimentplatform.repository.ConsentDocumentVersionRepository;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class ConsentCoverageService {

    private final ExperimentRepository experimentRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final ConsentDocumentVersionRepository versionRepository;
    private final ConsentAcceptanceRepository acceptanceRepository;
    private final OwnershipChecker ownershipChecker;

    public ConsentCoverageService(ExperimentRepository experimentRepository,
                                  EnrollmentRepository enrollmentRepository,
                                  ConsentDocumentVersionRepository versionRepository,
                                  ConsentAcceptanceRepository acceptanceRepository,
                                  OwnershipChecker ownershipChecker) {
        this.experimentRepository = experimentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.versionRepository = versionRepository;
        this.acceptanceRepository = acceptanceRepository;
        this.ownershipChecker = ownershipChecker;
    }

    @Transactional(readOnly = true)
    public ConsentCoverageDTO getCoverage(Long experimentId, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!ownershipChecker.canView(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to view this experiment");
        }

        ConsentDocumentVersion current = versionRepository
                .findFirstByExperimentIdAndStatus(experimentId, ConsentVersionStatus.CURRENT)
                .orElse(null);
        Map<Long, ConsentAcceptance> latestByEnrollment = new LinkedHashMap<>();
        acceptanceRepository.findForExperimentWithVersion(experimentId).forEach(acceptance ->
                latestByEnrollment.putIfAbsent(acceptance.getEnrollment().getId(), acceptance));
        List<ConsentEnrollmentStatusDTO> statuses = enrollmentRepository.findForConsentCoverage(experimentId)
                .stream().map(enrollment -> status(enrollment, current,
                        latestByEnrollment.get(enrollment.getId()))).toList();
        int accepted = (int) statuses.stream().filter(ConsentEnrollmentStatusDTO::currentVersionAccepted).count();

        return new ConsentCoverageDTO(experimentId,
                current != null ? current.getId() : null,
                current != null ? current.getVersionNumber() : null,
                current != null && current.isRequiresReconsent(),
                statuses.size(), accepted, statuses.size() - accepted, statuses);
    }

    private ConsentEnrollmentStatusDTO status(Enrollment enrollment, ConsentDocumentVersion current,
                                              ConsentAcceptance latest) {
        boolean acceptedCurrent = current != null && latest != null
                && current.getId().equals(latest.getConsentVersion().getId());
        return new ConsentEnrollmentStatusDTO(enrollment.getId(), enrollment.getParticipant().getId(),
                participantName(enrollment.getParticipant().getUser()), enrollment.getStatus(),
                latest != null ? latest.getConsentVersion().getVersionNumber() : null,
                latest != null ? latest.getAcceptedAt() : null, acceptedCurrent);
    }

    private String participantName(User user) {
        String name = ((user.getFirstName() == null ? "" : user.getFirstName()) + " "
                + (user.getLastName() == null ? "" : user.getLastName())).trim();
        return name.isEmpty() ? "Participante" : name;
    }
}
