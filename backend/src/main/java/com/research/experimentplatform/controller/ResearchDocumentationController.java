package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.*;
import com.research.experimentplatform.service.ConsentDocumentService;
import com.research.experimentplatform.service.ConsentCoverageService;
import com.research.experimentplatform.service.ExperimentIdentificationService;
import com.research.experimentplatform.service.ConsentWithdrawalService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/experiments/{experimentId}/documentation")
@Tag(name = "Documentación metodológica",
        description = "Identificación estructurada y consentimiento informado versionado")
public class ResearchDocumentationController {

    private final ExperimentIdentificationService identificationService;
    private final ConsentDocumentService consentService;
    private final ConsentCoverageService consentCoverageService;
    private final ConsentWithdrawalService consentWithdrawalService;

    public ResearchDocumentationController(ExperimentIdentificationService identificationService,
                                           ConsentDocumentService consentService,
                                           ConsentCoverageService consentCoverageService,
                                           ConsentWithdrawalService consentWithdrawalService) {
        this.identificationService = identificationService;
        this.consentService = consentService;
        this.consentCoverageService = consentCoverageService;
        this.consentWithdrawalService = consentWithdrawalService;
    }

    @GetMapping("/identification")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<ExperimentIdentificationDTO> getIdentification(
            @PathVariable Long experimentId, Authentication authentication) {
        return ResponseEntity.ok(identificationService.get(experimentId, supabaseId(authentication)));
    }

    @PutMapping("/identification")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<ExperimentIdentificationDTO> updateIdentification(
            @PathVariable Long experimentId,
            @Valid @RequestBody ExperimentIdentificationRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(identificationService.update(
                experimentId, request, supabaseId(authentication)));
    }

    /** Public to authenticated participants so they can read the exact document before accepting. */
    @GetMapping("/consent/current")
    public ResponseEntity<CurrentConsentDTO> getCurrentConsent(@PathVariable Long experimentId) {
        return ResponseEntity.ok(consentService.getCurrent(experimentId));
    }

    @GetMapping("/consent/versions")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<List<ConsentVersionDTO>> getConsentHistory(
            @PathVariable Long experimentId, Authentication authentication) {
        return ResponseEntity.ok(consentService.getHistory(experimentId, supabaseId(authentication)));
    }

    @GetMapping("/consent/coverage")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<ConsentCoverageDTO> getConsentCoverage(
            @PathVariable Long experimentId, Authentication authentication) {
        return ResponseEntity.ok(consentCoverageService.getCoverage(
                experimentId, supabaseId(authentication)));
    }

    @GetMapping("/consent/withdrawals")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<List<ConsentWithdrawalDTO>> getConsentWithdrawals(
            @PathVariable Long experimentId, Authentication authentication) {
        return ResponseEntity.ok(consentWithdrawalService.listForExperiment(
                experimentId, supabaseId(authentication)));
    }

    @PostMapping("/consent/versions")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<ConsentVersionDTO> publishConsent(
            @PathVariable Long experimentId,
            @Valid @RequestBody PublishConsentVersionRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(consentService.publish(
                experimentId, request, supabaseId(authentication)));
    }

    private static String supabaseId(Authentication authentication) {
        return (String) authentication.getDetails();
    }
}
