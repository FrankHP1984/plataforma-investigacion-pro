package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.*;
import com.research.experimentplatform.service.FactorialDesignService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/factorial-designs")
public class FactorialDesignController {
    private final FactorialDesignService service;

    public FactorialDesignController(FactorialDesignService service) { this.service = service; }

    @PostMapping("/experiments/{experimentId}")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<FactorialDesignDTO> configure(@PathVariable Long experimentId,
                                                        @Valid @RequestBody ConfigureFactorialRequest request,
                                                        Authentication authentication) {
        return ResponseEntity.ok(service.configure(experimentId, request, (String) authentication.getDetails()));
    }

    @GetMapping("/experiments/{experimentId}")
    public ResponseEntity<FactorialDesignDTO> get(@PathVariable Long experimentId) {
        return ResponseEntity.ok(service.get(experimentId));
    }

    @GetMapping("/experiments/{experimentId}/analysis")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<FactorialAnalysisDTO> analysis(@PathVariable Long experimentId,
                                                         Authentication authentication) {
        return ResponseEntity.ok(service.analysis(experimentId, (String) authentication.getDetails()));
    }
}
