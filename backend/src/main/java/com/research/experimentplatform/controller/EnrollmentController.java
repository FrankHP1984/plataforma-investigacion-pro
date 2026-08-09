package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.EnrollParticipantRequest;
import com.research.experimentplatform.dto.EnrollmentDTO;
import com.research.experimentplatform.dto.ConsentAcceptanceDTO;
import com.research.experimentplatform.dto.ConsentAgreementRequest;
import com.research.experimentplatform.dto.ConsentWithdrawalDTO;
import com.research.experimentplatform.dto.WithdrawConsentRequest;
import com.research.experimentplatform.model.EnrollmentStatus;
import com.research.experimentplatform.service.EnrollmentService;
import com.research.experimentplatform.service.ConsentWithdrawalService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/enrollments")
@Tag(name = "Inscripciones", description = "Inscripción de participantes y su progreso en el experimento")
public class EnrollmentController {

    private final EnrollmentService enrollmentService;
    private final ConsentWithdrawalService consentWithdrawalService;

    public EnrollmentController(EnrollmentService enrollmentService,
                                ConsentWithdrawalService consentWithdrawalService) {
        this.enrollmentService = enrollmentService;
        this.consentWithdrawalService = consentWithdrawalService;
    }

    @GetMapping("/{enrollmentId}")
    public ResponseEntity<EnrollmentDTO> getEnrollment(@PathVariable Long enrollmentId) {
        return ResponseEntity.ok(enrollmentService.getEnrollmentById(enrollmentId));
    }

    @PostMapping("/participants/{participantId}")
    @PreAuthorize("hasAnyRole('PARTICIPANT', 'ADMIN')")
    public ResponseEntity<EnrollmentDTO> enrollInExperiment(
            @PathVariable Long participantId,
            @Valid @RequestBody EnrollParticipantRequest request) {
        EnrollmentDTO enrollment = enrollmentService.enrollParticipant(participantId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(enrollment);
    }

    @GetMapping("/participants/{participantId}")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<Page<EnrollmentDTO>> getParticipantEnrollments(
            @PathVariable Long participantId, Pageable pageable) {
        Page<EnrollmentDTO> enrollments = enrollmentService.getParticipantEnrollments(participantId, pageable);
        return ResponseEntity.ok(enrollments);
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('PARTICIPANT', 'ADMIN')")
    public ResponseEntity<Page<EnrollmentDTO>> getMyEnrollments(
            Authentication authentication, Pageable pageable) {
        String supabaseId = (String) authentication.getDetails();
        Page<EnrollmentDTO> enrollments = enrollmentService.getEnrollmentsByUserId(supabaseId, pageable);
        return ResponseEntity.ok(enrollments);
    }

    @GetMapping("/experiments/{experimentId}")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<Page<EnrollmentDTO>> getExperimentEnrollments(
            @PathVariable Long experimentId, Pageable pageable) {
        Page<EnrollmentDTO> enrollments = enrollmentService.getExperimentEnrollments(experimentId, pageable);
        return ResponseEntity.ok(enrollments);
    }

    @PutMapping("/{enrollmentId}/status")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<EnrollmentDTO> updateEnrollmentStatus(
            @PathVariable Long enrollmentId,
            @RequestParam EnrollmentStatus status) {
        EnrollmentDTO enrollment = enrollmentService.updateEnrollmentStatus(enrollmentId, status);
        return ResponseEntity.ok(enrollment);
    }

    @PatchMapping("/{enrollmentId}/group")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<EnrollmentDTO> assignGroup(
            @PathVariable Long enrollmentId,
            @RequestParam(required = false) Long groupId) {
        EnrollmentDTO enrollment = enrollmentService.assignGroup(enrollmentId, groupId);
        return ResponseEntity.ok(enrollment);
    }

    @PutMapping("/{enrollmentId}/complete")
    @PreAuthorize("hasAnyRole('PARTICIPANT', 'ADMIN')")
    public ResponseEntity<EnrollmentDTO> completeEnrollment(
            @PathVariable Long enrollmentId,
            Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        EnrollmentDTO enrollment = enrollmentService.completeEnrollment(enrollmentId, supabaseId);
        return ResponseEntity.ok(enrollment);
    }

    @PostMapping("/{enrollmentId}/consent")
    @PreAuthorize("hasAnyRole('PARTICIPANT', 'ADMIN')")
    public ResponseEntity<ConsentAcceptanceDTO> acceptCurrentConsent(
            @PathVariable Long enrollmentId,
            @Valid @RequestBody ConsentAgreementRequest request,
            Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        return ResponseEntity.status(HttpStatus.CREATED).body(enrollmentService.acceptCurrentConsent(
                enrollmentId, request.consentAgreed(), request.consentVersionId(), supabaseId));
    }

    @PostMapping("/{enrollmentId}/consent/withdrawal")
    @PreAuthorize("hasRole('PARTICIPANT')")
    public ResponseEntity<ConsentWithdrawalDTO> withdrawConsent(
            @PathVariable Long enrollmentId,
            @Valid @RequestBody WithdrawConsentRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(consentWithdrawalService.withdraw(
                enrollmentId, request, (String) authentication.getDetails()));
    }

    @GetMapping("/{enrollmentId}/consent/withdrawal")
    @PreAuthorize("hasRole('PARTICIPANT')")
    public ResponseEntity<ConsentWithdrawalDTO> getOwnConsentWithdrawal(
            @PathVariable Long enrollmentId, Authentication authentication) {
        return ResponseEntity.ok(consentWithdrawalService.getOwn(
                enrollmentId, (String) authentication.getDetails()));
    }

    @DeleteMapping("/{enrollmentId}")
    @PreAuthorize("hasAnyRole('PARTICIPANT', 'ADMIN')")
    public ResponseEntity<Void> withdrawEnrollment(@PathVariable Long enrollmentId) {
        enrollmentService.withdrawEnrollment(enrollmentId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{enrollmentId}/force")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<Void> forceDeleteEnrollment(@PathVariable Long enrollmentId) {
        enrollmentService.forceDeleteEnrollment(enrollmentId);
        return ResponseEntity.noContent().build();
    }
}
