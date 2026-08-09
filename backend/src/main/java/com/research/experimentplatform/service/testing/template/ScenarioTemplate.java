package com.research.experimentplatform.service.testing.template;

import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.QuestionType;

import java.util.List;

// Forma en memoria de un fichero testing/scenarios/*.json. Ver testing/scenarios/README.md para
// el esquema completo y el porque de cada campo.
public record ScenarioTemplate(
        String templateId,
        String templateVersion,
        DesignType designType,
        String title,
        String description,
        String consentText,
        String debriefingText,
        int participantCount,
        List<String> groups,
        List<PhaseTemplate> phases,
        FactorialTemplate factorial,
        MixedTemplate mixed
) {

    public record PhaseTemplate(
            String name,
            int phaseOrder,
            Integer startOffsetDays,
            Integer endOffsetDays,
            List<QuestionTemplate> questions
    ) {}

    public record QuestionTemplate(
            String text,
            QuestionType type,
            List<String> options,
            Integer minValue,
            Integer maxValue,
            boolean required,
            int questionOrder,
            ResponseProfile profile,
            List<ResponseProfile> profileByGroup,
            List<List<ResponseProfile>> profileByGroupAndCondition
    ) {}

    // kind: NORMAL (mean, sd) | CATEGORICAL (weights, alineado con options) |
    // BOOLEAN (probabilityTrue) | TEXT (pool)
    public record ResponseProfile(
            String kind,
            Double mean,
            Double sd,
            List<Double> weights,
            Double probabilityTrue,
            List<String> pool
    ) {}

    public record FactorialTemplate(List<FactorTemplate> factors) {}

    public record FactorTemplate(String name, List<LevelTemplate> levels) {}

    public record LevelTemplate(String name, String code) {}

    public record MixedTemplate(
            String betweenFactorName,
            String withinFactorName,
            List<LevelTemplate> withinLevels,
            String sequenceMethod
    ) {}
}
