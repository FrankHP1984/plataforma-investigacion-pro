package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.ConfigureMixedDesignRequest;
import com.research.experimentplatform.dto.MixedDesignDTO;
import com.research.experimentplatform.dto.ParticipantStudyEventDTO;
import com.research.experimentplatform.service.MixedDesignService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/mixed-designs")
public class MixedDesignController {
    private final MixedDesignService service;

    public MixedDesignController(MixedDesignService service) {
        this.service = service;
    }

    @PutMapping("/experiments/{experimentId}")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<MixedDesignDTO> configure(@PathVariable Long experimentId,
                                                     @Valid @RequestBody ConfigureMixedDesignRequest request,
                                                     Authentication authentication) {
        return ResponseEntity.ok(service.configure(experimentId, request,
                (String) authentication.getDetails()));
    }

    @GetMapping("/experiments/{experimentId}")
    public ResponseEntity<MixedDesignDTO> get(@PathVariable Long experimentId) {
        return ResponseEntity.ok(service.get(experimentId));
    }

    @GetMapping("/enrollments/{enrollmentId}/events")
    public ResponseEntity<List<ParticipantStudyEventDTO>> enrollmentEvents(@PathVariable Long enrollmentId) {
        return ResponseEntity.ok(service.getEnrollmentEvents(enrollmentId));
    }
}
