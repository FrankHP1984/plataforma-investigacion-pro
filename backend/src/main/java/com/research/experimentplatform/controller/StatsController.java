package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.ExperimentComparisonsDTO;
import com.research.experimentplatform.dto.ExperimentOverviewStatsDTO;
import com.research.experimentplatform.dto.ExperimentLongitudinalDTO;
import com.research.experimentplatform.dto.ExperimentPowerDTO;
import com.research.experimentplatform.dto.ExperimentQualitativeDTO;
import com.research.experimentplatform.dto.ExperimentReliabilityDTO;
import com.research.experimentplatform.dto.ExperimentRelationshipsDTO;
import com.research.experimentplatform.dto.ExperimentReportDTO;
import com.research.experimentplatform.dto.ExperimentStatsDTO;
import com.research.experimentplatform.dto.ExperimentMixedAnalysisDTO;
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
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<ExperimentStatsDTO> getExperimentStats(
            @PathVariable Long experimentId,
            Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        return ResponseEntity.ok(statsService.getExperimentStats(experimentId, supabaseId));
    }

    // Pestaña "Resumen": descriptivos por pregunta (media/mediana/DE o frecuencias, según el
    // tipo) y calidad de dato (attention checks). Común a cualquier designType, a diferencia de
    // /stats que es solo progreso operativo del estudio.
    @GetMapping("/{experimentId}/stats/overview")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<ExperimentOverviewStatsDTO> getExperimentOverviewStats(
            @PathVariable Long experimentId,
            Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        return ResponseEntity.ok(statsService.getExperimentOverviewStats(experimentId, supabaseId));
    }

    // Pestaña "Comparaciones" (Bloque III): t-test/ANOVA/TOST según designType. El propio cuerpo
    // de la respuesta indica con applicable/reason si este experimento tiene una comparación
    // válida — el frontend no decide nada mirando el tipo de diseño por su cuenta.
    @GetMapping("/{experimentId}/stats/comparisons")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<ExperimentComparisonsDTO> getExperimentComparisons(
            @PathVariable Long experimentId,
            Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        return ResponseEntity.ok(statsService.getExperimentComparisons(experimentId, supabaseId));
    }

    @GetMapping("/{experimentId}/stats/mixed")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<ExperimentMixedAnalysisDTO> getMixedAnalysis(
            @PathVariable Long experimentId, Authentication authentication) {
        return ResponseEntity.ok(statsService.getMixedAnalysis(experimentId,
                (String) authentication.getDetails()));
    }

    // Pestaña "Fiabilidad" (Fase 4): alfa de Cronbach, correlación ítem-total y puntuación
    // compuesta por cada MeasurementScale que el investigador haya definido para este experimento.
    // applicable=false (con reason) si todavía no ha definido ninguna escala.
    @GetMapping("/{experimentId}/stats/reliability")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<ExperimentReliabilityDTO> getExperimentReliability(
            @PathVariable Long experimentId,
            Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        return ResponseEntity.ok(statsService.getExperimentReliability(experimentId, supabaseId));
    }

    // Pestaña "Relaciones" (Fase 5): correlación de Pearson + regresión bivariada entre cada par
    // de preguntas NUMBER/SCALE del experimento. No depende del designType (a diferencia de
    // /stats/comparisons): applicable=false (con reason) si hay menos de 2 preguntas numéricas o
    // si ningún par tiene todavía suficientes respuestas emparejadas.
    @GetMapping("/{experimentId}/stats/relationships")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<ExperimentRelationshipsDTO> getExperimentRelationships(
            @PathVariable Long experimentId,
            Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        return ResponseEntity.ok(statsService.getExperimentRelationships(experimentId, supabaseId));
    }

    // Pestaña "Cualitativo" (Fase 6): frecuencia de palabras y longitud media de respuesta por
    // cada pregunta de texto libre. applicable=false si el experimento no tiene preguntas TEXT.
    @GetMapping("/{experimentId}/stats/qualitative")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<ExperimentQualitativeDTO> getExperimentQualitative(
            @PathVariable Long experimentId,
            Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        return ResponseEntity.ok(statsService.getExperimentQualitative(experimentId, supabaseId));
    }

    // Pestaña "Longitudinal" (Fase 7): serie temporal (media/DE por fase) + tendencia OLS. Solo
    // aplica a designType==LONGITUDINAL.
    @GetMapping("/{experimentId}/stats/longitudinal")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<ExperimentLongitudinalDTO> getExperimentLongitudinal(
            @PathVariable Long experimentId,
            Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        return ResponseEntity.ok(statsService.getExperimentLongitudinal(experimentId, supabaseId));
    }

    // Pestaña "Potencia" (Fase 8): tamaño de muestra recomendado (aproximación de Cohen) vs.
    // actual, por cada comparación ya calculada en /stats/comparisons.
    @GetMapping("/{experimentId}/stats/power")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<ExperimentPowerDTO> getExperimentPower(
            @PathVariable Long experimentId,
            Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        return ResponseEntity.ok(statsService.getExperimentPower(experimentId, supabaseId));
    }

    // Fase 9: informe de texto en estilo APA que da formato a todo lo ya calculado por el resto de
    // endpoints de /stats (no recalcula nada), pensado para exportar/pegar en un apartado de
    // Resultados.
    @GetMapping("/{experimentId}/stats/report")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<ExperimentReportDTO> getExperimentReport(
            @PathVariable Long experimentId,
            Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        return ResponseEntity.ok(statsService.getExperimentReport(experimentId, supabaseId));
    }
}
