package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.ExperimentStatsDTO;
import com.research.experimentplatform.service.StatsService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/experiments")
@Tag(name = "Estadísticas", description = "Estadísticas agregadas de participación y progreso de un experimento")
public class StatsController {

    private final StatsService statsService;

    public StatsController(StatsService statsService) {
        this.statsService = statsService;
    }

    @GetMapping("/{experimentId}/stats")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'ADMIN')")
    public ResponseEntity<ExperimentStatsDTO> getExperimentStats(
            @PathVariable Long experimentId,
            Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        return ResponseEntity.ok(statsService.getExperimentStats(experimentId, supabaseId));
    }
}
