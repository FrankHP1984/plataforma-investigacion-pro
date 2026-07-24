package com.research.experimentplatform.dto;

public record PhaseStatsDTO(
        Long phaseId,
        String phaseName,
        int totalQuestions,
        long responsesReceived,
        double responseRate,
        // Aproximación: tiempo entre la primera y la última respuesta de la fase por cada
        // inscripción, promediado. null si no hay suficientes datos (menos de 2 respuestas).
        Double avgCompletionSeconds
) {
}
