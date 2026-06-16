package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.CreateExperimentRequest;
import com.research.experimentplatform.dto.ExperimentDTO;
import com.research.experimentplatform.dto.UpdateExperimentRequest;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.EnrollmentStatus;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.UserRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import com.research.experimentplatform.validation.ExperimentValidator;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class ExperimentService {

    private final ExperimentRepository experimentRepository;
    private final UserRepository userRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final OwnershipChecker ownershipChecker;
    private final ExperimentValidator experimentValidator;

    public ExperimentService(ExperimentRepository experimentRepository,
                             UserRepository userRepository,
                             EnrollmentRepository enrollmentRepository,
                             OwnershipChecker ownershipChecker,
                             ExperimentValidator experimentValidator) {
        this.experimentRepository = experimentRepository;
        this.userRepository = userRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.ownershipChecker = ownershipChecker;
        this.experimentValidator = experimentValidator;
    }

    @Transactional
    public ExperimentDTO createExperiment(CreateExperimentRequest request, String supabaseId) {
        User owner = userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Owner not found"));

        if (owner.getRole() != UserRole.RESEARCHER && owner.getRole() != UserRole.ADMIN) {
            throw new ForbiddenException("Only researchers can create experiments");
        }

        experimentValidator.validateStartDateNotInPast(request.startDate());
        experimentValidator.validateExperimentDates(request.startDate(), request.endDate());

        Experiment experiment = new Experiment();
        experiment.setTitle(request.title());
        experiment.setDescription(request.description());
        experiment.setDesignType(request.designType());
        experiment.setStartDate(request.startDate());
        experiment.setEndDate(request.endDate());
        experiment.setStatus(ExperimentStatus.DRAFT);
        experiment.setOwner(owner);
        experiment.setConsentText(request.consentText());
        experiment.setDebriefingText(request.debriefingText());

        Experiment created = experimentRepository.save(experiment);
        return convertToDTO(created);
    }

    public ExperimentDTO getExperiment(Long id) {
        Experiment experiment = experimentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        return convertToDTO(experiment);
    }

    public Page<ExperimentDTO> getAllExperiments(Pageable pageable) {
        return experimentRepository.findAll(pageable)
                .map(this::convertToDTO);
    }

    public Page<ExperimentDTO> getExperimentsByOwner(String supabaseId, Pageable pageable) {
        User owner = userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Owner not found"));
        return experimentRepository.findByOwnerId(owner.getId(), pageable)
                .map(this::convertToDTO);
    }

    @Transactional
    public ExperimentDTO updateExperiment(Long id, UpdateExperimentRequest request, String supabaseId) {
        Experiment experiment = experimentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));

        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to modify this experiment");
        }

        if (experiment.getStatus() == ExperimentStatus.FINISHED) {
            if (request.startDate() != null || request.endDate() != null) {
                throw new BadRequestException("Cannot change dates of a finished experiment");
            }
        }

        if (experiment.getStatus() == ExperimentStatus.ACTIVE && request.startDate() != null) {
            throw new BadRequestException("Cannot change the start date of an active experiment");
        }

        LocalDateTime effectiveStart;
        if (request.startDate() != null) {
            effectiveStart = request.startDate();
        } else {
            effectiveStart = experiment.getStartDate();
        }

        LocalDateTime effectiveEnd;
        if (request.endDate() != null) {
            effectiveEnd = request.endDate();
        } else {
            effectiveEnd = experiment.getEndDate();
        }
        experimentValidator.validateStartDateNotInPast(request.startDate());
        experimentValidator.validateExperimentDates(effectiveStart, effectiveEnd);
        experimentValidator.validatePhasesWithinRange(experiment.getId(), effectiveStart, effectiveEnd);

        if (request.title() != null) {
            experiment.setTitle(request.title());
        }
        if (request.description() != null) {
            experiment.setDescription(request.description());
        }
        if (request.designType() != null && request.designType() != experiment.getDesignType()) {
            experimentValidator.validateStructureEditable(experiment);
            experiment.setDesignType(request.designType());
        }
        if (request.startDate() != null) {
            experiment.setStartDate(request.startDate());
        }
        if (request.endDate() != null) {
            experiment.setEndDate(request.endDate());
        }
        if (request.status() != null) {
            experimentValidator.validateStatusTransition(experiment.getStatus(), request.status());
            if (request.status() == ExperimentStatus.ACTIVE) {
                experimentValidator.validateDesignTypeForActivation(experiment);
                List<Enrollment> pending = enrollmentRepository.findByExperimentIdAndStatus(
                        experiment.getId(), EnrollmentStatus.PENDING);
                for (Enrollment e : pending) {
                    e.setStatus(EnrollmentStatus.ACTIVE);
                }
                enrollmentRepository.saveAll(pending);
            }
            experiment.setStatus(request.status());
        }
        if (request.consentText() != null) {
            experiment.setConsentText(request.consentText());
        }
        if (request.debriefingText() != null) {
            experiment.setDebriefingText(request.debriefingText());
        }

        Experiment result = experimentRepository.save(experiment);
        return convertToDTO(result);
    }

    @Transactional
    public ExperimentDTO finishExperiment(Long id, String supabaseId) {
        Experiment experiment = experimentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));

        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to modify this experiment");
        }

        if (experiment.getStatus() != ExperimentStatus.ACTIVE) {
            throw new BadRequestException("Only active experiments can be finished");
        }

        experiment.setStatus(ExperimentStatus.FINISHED);
        return convertToDTO(experimentRepository.save(experiment));
    }

    @Transactional
    public void deleteExperiment(Long id, String supabaseId) {
        Experiment experiment = experimentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to modify this experiment");
        }
        if (experiment.getStatus() == ExperimentStatus.ACTIVE) {
            throw new BadRequestException("Cannot delete an active experiment. Finish it first.");
        }
        experimentRepository.delete(experiment);
    }

    public ExperimentDTO convertToDTO(Experiment experiment) {
        return new ExperimentDTO(
                experiment.getId(),
                experiment.getTitle(),
                experiment.getDescription(),
                experiment.getDesignType(),
                experiment.getStartDate(),
                experiment.getEndDate(),
                experiment.getStatus(),
                experiment.getOwner().getId(),
                experiment.getConsentText(),
                experiment.getDebriefingText()
        );
    }
}
