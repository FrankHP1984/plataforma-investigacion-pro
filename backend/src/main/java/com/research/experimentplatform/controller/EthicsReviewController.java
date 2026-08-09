package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.EthicsReviewRecordDTO;
import com.research.experimentplatform.dto.EthicsReviewRecordRequest;
import com.research.experimentplatform.service.EthicsReviewService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/experiments/{experimentId}/ethics-reviews")
@PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
@Tag(name = "Revisión ética", description = "Registro de evidencia de decisiones externas; Epistelaris no concede aprobación ética")
public class EthicsReviewController {
    private final EthicsReviewService ethicsReviewService;

    public EthicsReviewController(EthicsReviewService ethicsReviewService) {
        this.ethicsReviewService = ethicsReviewService;
    }

    @GetMapping
    public ResponseEntity<List<EthicsReviewRecordDTO>> list(@PathVariable Long experimentId,
                                                            Authentication authentication) {
        return ResponseEntity.ok(ethicsReviewService.list(experimentId, supabaseId(authentication)));
    }

    @PostMapping
    public ResponseEntity<EthicsReviewRecordDTO> record(@PathVariable Long experimentId,
                                                        @Valid @RequestBody EthicsReviewRecordRequest request,
                                                        Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ethicsReviewService.record(experimentId, request, supabaseId(authentication)));
    }

    private static String supabaseId(Authentication authentication) {
        return (String) authentication.getDetails();
    }
}
