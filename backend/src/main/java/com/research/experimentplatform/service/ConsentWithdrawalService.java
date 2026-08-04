package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.ConsentWithdrawalDTO;
import com.research.experimentplatform.dto.WithdrawConsentRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ConflictException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.*;
import com.research.experimentplatform.security.OwnershipChecker;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ConsentWithdrawalService {

    static final String REVIEW_NOTICE = "La declaración queda registrada para revisión humana y, cuando "
            + "corresponda, legal. Epistelaris no elimina ni modifica automáticamente los datos ya recogidos.";

    private final ConsentWithdrawalRepository withdrawalRepository;
    private final ConsentAcceptanceRepository acceptanceRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final UserRepository userRepository;
    private final ParticipantRepository participantRepository;
    private final ExperimentRepository experimentRepository;
    private final OwnershipChecker ownershipChecker;

    public ConsentWithdrawalService(ConsentWithdrawalRepository withdrawalRepository,
                                    ConsentAcceptanceRepository acceptanceRepository,
                                    EnrollmentRepository enrollmentRepository,
                                    UserRepository userRepository,
                                    ParticipantRepository participantRepository,
                                    ExperimentRepository experimentRepository,
                                    OwnershipChecker ownershipChecker) {
        this.withdrawalRepository = withdrawalRepository;
        this.acceptanceRepository = acceptanceRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.userRepository = userRepository;
        this.participantRepository = participantRepository;
        this.experimentRepository = experimentRepository;
        this.ownershipChecker = ownershipChecker;
    }

    @Transactional
    public ConsentWithdrawalDTO withdraw(Long enrollmentId, WithdrawConsentRequest request, String supabaseId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment not found"));
        requireOwnEnrollment(enrollment, supabaseId);

        ConsentWithdrawal existing = withdrawalRepository.findByEnrollmentId(enrollmentId).orElse(null);
        if (existing != null) {
            if (existing.getDataDispositionDeclaration() == request.dataDispositionDeclaration()
                    && java.util.Objects.equals(existing.getReason(), normalize(request.reason()))) {
                return toDTO(existing);
            }
            throw new ConflictException("Consent was already withdrawn; the immutable declaration cannot be changed");
        }

        ConsentAcceptance latest = acceptanceRepository.findFirstByEnrollmentIdOrderByAcceptedAtDesc(enrollmentId)
                .orElseThrow(() -> new BadRequestException(
                        "Consent cannot be withdrawn because no acceptance is recorded for this enrollment"));
        ConsentWithdrawal withdrawal = new ConsentWithdrawal(enrollment, latest,
                request.dataDispositionDeclaration(), normalize(request.reason()), LocalDateTime.now(), supabaseId);
        try {
            ConsentWithdrawal saved = withdrawalRepository.saveAndFlush(withdrawal);
            // Withdrawal closes future participation, but does not rewrite a study already completed.
            if (enrollment.getStatus() == EnrollmentStatus.ACTIVE
                    || enrollment.getStatus() == EnrollmentStatus.PENDING) {
                enrollment.setStatus(EnrollmentStatus.WITHDRAWN);
                enrollmentRepository.save(enrollment);
            }
            return toDTO(saved);
        } catch (DataIntegrityViolationException ex) {
            ConsentWithdrawal concurrent = withdrawalRepository.findByEnrollmentId(enrollmentId).orElseThrow(() -> ex);
            if (concurrent.getDataDispositionDeclaration() == request.dataDispositionDeclaration()
                    && java.util.Objects.equals(concurrent.getReason(), normalize(request.reason()))) {
                return toDTO(concurrent);
            }
            throw new ConflictException("Consent was already withdrawn; the immutable declaration cannot be changed");
        }
    }

    @Transactional(readOnly = true)
    public ConsentWithdrawalDTO getOwn(Long enrollmentId, String supabaseId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment not found"));
        requireOwnEnrollment(enrollment, supabaseId);
        return withdrawalRepository.findByEnrollmentId(enrollmentId).map(this::toDTO)
                .orElseThrow(() -> new ResourceNotFoundException("Consent withdrawal not found"));
    }

    @Transactional(readOnly = true)
    public List<ConsentWithdrawalDTO> listForExperiment(Long experimentId, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!ownershipChecker.canView(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to view this experiment");
        }
        return withdrawalRepository.findByEnrollmentExperimentIdOrderByWithdrawnAtDesc(experimentId)
                .stream().map(this::toDTO).toList();
    }

    private void requireOwnEnrollment(Enrollment enrollment, String supabaseId) {
        User user = userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Participant participant = participantRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ForbiddenException("Only the enrolled participant can withdraw consent"));
        if (!enrollment.getParticipant().getId().equals(participant.getId())) {
            throw new ForbiddenException("You can only withdraw consent for your own enrollment");
        }
    }

    private ConsentWithdrawalDTO toDTO(ConsentWithdrawal withdrawal) {
        ConsentAcceptance acceptance = withdrawal.getConsentAcceptance();
        return new ConsentWithdrawalDTO(withdrawal.getId(), withdrawal.getEnrollment().getId(),
                withdrawal.getEnrollment().getParticipant().getId(), acceptance.getId(),
                acceptance.getConsentVersion().getId(), acceptance.getConsentVersion().getVersionNumber(),
                withdrawal.getDataDispositionDeclaration(), withdrawal.getReason(), withdrawal.getWithdrawnAt(),
                false, true, REVIEW_NOTICE);
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
