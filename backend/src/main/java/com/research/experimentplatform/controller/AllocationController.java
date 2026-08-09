package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.AllocationPlanDTO;
import com.research.experimentplatform.dto.AllocationSimulationDTO;
import com.research.experimentplatform.dto.AllocationAuditEventDTO;
import com.research.experimentplatform.dto.ConfigureAllocationRequest;
import com.research.experimentplatform.service.AllocationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/allocation/experiments/{experimentId}")
@PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
public class AllocationController {
    private final AllocationService allocationService;

    public AllocationController(AllocationService allocationService) {
        this.allocationService = allocationService;
    }

    @PostMapping
    public ResponseEntity<AllocationPlanDTO> configure(@PathVariable Long experimentId,
            @Valid @RequestBody ConfigureAllocationRequest request, Authentication authentication) {
        return ResponseEntity.ok(allocationService.configure(
                experimentId, request, (String) authentication.getDetails()));
    }

    @GetMapping
    public ResponseEntity<AllocationPlanDTO> get(@PathVariable Long experimentId, Authentication authentication) {
        return ResponseEntity.ok(allocationService.getCurrent(experimentId, (String) authentication.getDetails()));
    }

    @PostMapping("/simulate")
    public ResponseEntity<AllocationSimulationDTO> simulate(@PathVariable Long experimentId,
            Authentication authentication) {
        return ResponseEntity.ok(allocationService.simulate(experimentId, (String) authentication.getDetails()));
    }

    @PostMapping("/lock")
    public ResponseEntity<AllocationPlanDTO> lock(@PathVariable Long experimentId, Authentication authentication) {
        return ResponseEntity.ok(allocationService.lock(experimentId, (String) authentication.getDetails()));
    }

    @GetMapping("/audit")
    public ResponseEntity<List<AllocationAuditEventDTO>> audit(@PathVariable Long experimentId,
            Authentication authentication) {
        return ResponseEntity.ok(allocationService.auditTrail(
                experimentId, (String) authentication.getDetails()));
    }
}
