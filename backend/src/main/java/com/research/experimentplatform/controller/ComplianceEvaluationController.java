package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.*;
import com.research.experimentplatform.service.ComplianceEvaluationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/experiments/{experimentId}/compliance-evaluations")
@PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
@Tag(name = "Matriz de evidencia", description = "Evaluaciones versionadas; no certifican cumplimiento automáticamente")
public class ComplianceEvaluationController {
    private final ComplianceEvaluationService service;

    public ComplianceEvaluationController(ComplianceEvaluationService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<ComplianceMatrixDTO> create(@PathVariable Long experimentId,
            @Valid @RequestBody CreateComplianceEvaluationRequest request, Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(experimentId, request, user(authentication)));
    }

    @GetMapping
    public List<ComplianceMatrixDTO> list(@PathVariable Long experimentId, Authentication authentication) {
        return service.list(experimentId, user(authentication));
    }

    @GetMapping("/{evaluationId}")
    public ComplianceMatrixDTO get(@PathVariable Long experimentId, @PathVariable Long evaluationId,
                                   Authentication authentication) {
        return service.get(experimentId, evaluationId, user(authentication));
    }

    @PostMapping("/{evaluationId}/items/{itemResultId}/revisions")
    public ResponseEntity<ComplianceMatrixDTO> reviseItem(@PathVariable Long experimentId,
            @PathVariable Long evaluationId, @PathVariable Long itemResultId,
            @Valid @RequestBody ReviseComplianceItemRequest request, Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.reviseItem(experimentId, evaluationId, itemResultId, request, user(authentication)));
    }

    @GetMapping(value = "/{evaluationId}/export.json", produces = MediaType.APPLICATION_JSON_VALUE)
    public ComplianceMatrixDTO exportJson(@PathVariable Long experimentId, @PathVariable Long evaluationId,
                                          Authentication authentication) {
        return service.get(experimentId, evaluationId, user(authentication));
    }

    @GetMapping(value = "/{evaluationId}/export.csv", produces = "text/csv")
    public ResponseEntity<byte[]> exportCsv(@PathVariable Long experimentId, @PathVariable Long evaluationId,
                                            Authentication authentication) {
        byte[] content = service.exportCsv(experimentId, evaluationId, user(authentication))
                .getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=matriz-evidencia-" + evaluationId + ".csv")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(content);
    }

    private static String user(Authentication authentication) { return (String) authentication.getDetails(); }
}
