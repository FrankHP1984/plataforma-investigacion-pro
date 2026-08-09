package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.*;
import com.research.experimentplatform.service.ResearchProtocolService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/experiments/{experimentId}/protocol")
@PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
@Tag(name = "Protocolo de investigación",
        description = "Versiones congeladas y enmiendas trazables del protocolo")
public class ResearchProtocolController {

    private final ResearchProtocolService protocolService;

    public ResearchProtocolController(ResearchProtocolService protocolService) {
        this.protocolService = protocolService;
    }

    @GetMapping
    public ResponseEntity<ResearchProtocolDTO> get(@PathVariable Long experimentId,
                                                   Authentication authentication) {
        return ResponseEntity.ok(protocolService.get(experimentId, supabaseId(authentication)));
    }

    @PostMapping
    public ResponseEntity<ResearchProtocolDTO> create(@PathVariable Long experimentId,
                                                      @Valid @RequestBody CreateProtocolRequest request,
                                                      Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(protocolService.create(experimentId, request, supabaseId(authentication)));
    }

    @PutMapping("/versions/{versionId}")
    public ResponseEntity<ProtocolVersionDTO> updateDraft(@PathVariable Long experimentId,
                                                          @PathVariable Long versionId,
                                                          @Valid @RequestBody UpdateProtocolDraftRequest request,
                                                          Authentication authentication) {
        return ResponseEntity.ok(protocolService.updateDraft(
                experimentId, versionId, request, supabaseId(authentication)));
    }

    @PostMapping("/versions/{versionId}/freeze")
    public ResponseEntity<ProtocolVersionDTO> freeze(@PathVariable Long experimentId,
                                                     @PathVariable Long versionId,
                                                     Authentication authentication) {
        return ResponseEntity.ok(protocolService.freeze(experimentId, versionId, supabaseId(authentication)));
    }

    @PostMapping("/amendments")
    public ResponseEntity<ProtocolVersionDTO> createAmendment(
            @PathVariable Long experimentId,
            @Valid @RequestBody CreateProtocolAmendmentRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(protocolService.createAmendment(
                experimentId, request, supabaseId(authentication)));
    }

    private static String supabaseId(Authentication authentication) {
        return (String) authentication.getDetails();
    }
}
