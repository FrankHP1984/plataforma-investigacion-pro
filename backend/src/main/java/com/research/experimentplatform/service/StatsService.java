package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.AttentionCheckQuestionResultDTO;
import com.research.experimentplatform.dto.AttentionCheckSummaryDTO;
import com.research.experimentplatform.dto.BaselineEquivalenceItemDTO;
import com.research.experimentplatform.dto.BaselineEquivalenceSummaryDTO;
import com.research.experimentplatform.dto.ComparisonResultDTO;
import com.research.experimentplatform.dto.ExperimentComparisonsDTO;
import com.research.experimentplatform.dto.ExperimentLongitudinalDTO;
import com.research.experimentplatform.dto.ExperimentOverviewStatsDTO;
import com.research.experimentplatform.dto.ExperimentQualitativeDTO;
import com.research.experimentplatform.dto.ExperimentReliabilityDTO;
import com.research.experimentplatform.dto.ExperimentRelationshipsDTO;
import com.research.experimentplatform.dto.ExperimentStatsDTO;
import com.research.experimentplatform.dto.GroupStatsDTO;
import com.research.experimentplatform.dto.LongitudinalQuestionDTO;
import com.research.experimentplatform.dto.LongitudinalTimePointDTO;
import com.research.experimentplatform.dto.NumericSummaryDTO;
import com.research.experimentplatform.dto.PhaseStatsDTO;
import com.research.experimentplatform.dto.PowerAnalysisItemDTO;
import com.research.experimentplatform.dto.ExperimentPowerDTO;
import com.research.experimentplatform.dto.QuestionOverviewStatsDTO;
import com.research.experimentplatform.dto.RelationshipResultDTO;
import com.research.experimentplatform.dto.ExperimentReportDTO;
import com.research.experimentplatform.dto.ReportSectionDTO;
import com.research.experimentplatform.dto.ScaleItemStatDTO;
import com.research.experimentplatform.dto.ScaleReliabilityDTO;
import com.research.experimentplatform.dto.TextQuestionStatsDTO;
import com.research.experimentplatform.dto.TostResultDTO;
import com.research.experimentplatform.dto.WordFrequencyDTO;
import com.research.experimentplatform.dto.ExperimentMixedAnalysisDTO;
import com.research.experimentplatform.dto.MixedCellStatsDTO;
import com.research.experimentplatform.dto.MixedInteractionContrastDTO;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.EnrollmentStatus;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.FactorLevel;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.MeasurementScale;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.model.Question;
import com.research.experimentplatform.model.QuestionType;
import com.research.experimentplatform.model.Response;
import com.research.experimentplatform.model.ScaleItem;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.GroupRepository;
import com.research.experimentplatform.repository.MeasurementScaleRepository;
import com.research.experimentplatform.repository.PhaseRepository;
import com.research.experimentplatform.repository.QuestionRepository;
import com.research.experimentplatform.repository.ResponseRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import org.apache.commons.math3.distribution.FDistribution;
import org.apache.commons.math3.distribution.TDistribution;
import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class StatsService {

    // Stopwords en español para el análisis de frecuencia de palabras (Fase 6). Lista fija y
    // conservadora de artículos, preposiciones, pronombres y conjunciones muy comunes: no es un
    // lematizador ni un analizador lingüístico completo, solo filtra ruido obvio.
    private static final Set<String> STOPWORDS_ES = Set.of(
            "de", "la", "que", "el", "en", "y", "a", "los", "del", "se", "las", "por", "un", "para",
            "con", "no", "una", "su", "al", "lo", "como", "mas", "más", "pero", "sus", "le", "ya", "o",
            "este", "si", "sí", "porque", "esta", "entre", "cuando", "muy", "sin", "sobre", "también",
            "tambien", "me", "hasta", "hay", "donde", "quien", "desde", "todo", "nos", "durante",
            "todos", "uno", "les", "ni", "contra", "otros", "ese", "eso", "ante", "ellos", "e", "esto",
            "mi", "antes", "algunos", "unos", "yo", "otro", "otras", "otra", "tanto",
            "esa", "estos", "mucho", "quienes", "nada", "muchos", "cual", "poco", "ella", "estar",
            "estas", "algunas", "algo", "nosotros", "mis", "tu", "te", "ti", "tus", "ellas", "es",
            "soy", "eres", "somos", "son", "ser", "fue", "era", "fui", "eran", "the", "and", "for");

    // Constantes de la aproximación de Cohen (1988) para el tamaño de muestra recomendado
    // (Fase 8): z de la cola de alfa=.05 a dos colas (1.96) y z de potencia=.80 (0.84).
    private static final double Z_ALPHA2 = 1.96;
    private static final double Z_BETA = 0.84;

    private final ExperimentRepository experimentRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final GroupRepository groupRepository;
    private final PhaseRepository phaseRepository;
    private final QuestionRepository questionRepository;
    private final ResponseRepository responseRepository;
    private final OwnershipChecker ownershipChecker;
    private final MeasurementScaleRepository measurementScaleRepository;

    public StatsService(ExperimentRepository experimentRepository,
                         EnrollmentRepository enrollmentRepository,
                         GroupRepository groupRepository,
                         PhaseRepository phaseRepository,
                         QuestionRepository questionRepository,
                         ResponseRepository responseRepository,
                         OwnershipChecker ownershipChecker,
                         MeasurementScaleRepository measurementScaleRepository) {
        this.experimentRepository = experimentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.groupRepository = groupRepository;
        this.phaseRepository = phaseRepository;
        this.questionRepository = questionRepository;
        this.responseRepository = responseRepository;
        this.ownershipChecker = ownershipChecker;
        this.measurementScaleRepository = measurementScaleRepository;
    }

    public ExperimentStatsDTO getExperimentStats(Long experimentId, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to view stats for this experiment");
        }

        List<Enrollment> enrollments = enrollmentRepository.findByExperimentId(experimentId);
        long total = enrollments.size();
        long active = enrollments.stream().filter(e -> e.getStatus() == EnrollmentStatus.ACTIVE).count();
        long completed = enrollments.stream().filter(e -> e.getStatus() == EnrollmentStatus.COMPLETED).count();
        double completionRate = percentage(completed, total);

        List<GroupStatsDTO> byGroup = groupRepository.findByExperimentId(experimentId).stream()
                .map(group -> groupStats(group, enrollments))
                .toList();

        List<Response> allResponses = responseRepository.findByExperimentId(experimentId);
        List<PhaseStatsDTO> byPhase = phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(experimentId).stream()
                .map(phase -> phaseStats(phase, allResponses, total))
                .toList();

        return new ExperimentStatsDTO(total, active, completed, completionRate, byGroup, byPhase);
    }

    private GroupStatsDTO groupStats(Group group, List<Enrollment> enrollments) {
        List<Enrollment> inGroup = enrollments.stream()
                .filter(e -> e.getGroup() != null && e.getGroup().getId().equals(group.getId()))
                .toList();
        long enrolled = inGroup.size();
        long completed = inGroup.stream().filter(e -> e.getStatus() == EnrollmentStatus.COMPLETED).count();
        return new GroupStatsDTO(group.getId(), group.getName(), enrolled, completed, percentage(completed, enrolled));
    }

    private PhaseStatsDTO phaseStats(Phase phase, List<Response> allResponses, long totalEnrollments) {
        long questionCount = questionRepository.countByPhaseId(phase.getId());

        List<Response> phaseResponses = allResponses.stream()
                .filter(r -> r.getQuestion().getPhase().getId().equals(phase.getId()))
                .toList();
        long responsesReceived = phaseResponses.size();
        long possibleResponses = questionCount * totalEnrollments;
        double responseRate = percentage(responsesReceived, possibleResponses);

        Double avgCompletionSeconds = averageCompletionSeconds(phaseResponses);

        return new PhaseStatsDTO(phase.getId(), phase.getName(), (int) questionCount,
                responsesReceived, responseRate, avgCompletionSeconds);
    }

    // Duración por inscripción = última respuesta - primera respuesta de esa fase. Se promedia
    // solo entre inscripciones con al menos 2 respuestas (con 1 sola no hay intervalo que medir).
    private Double averageCompletionSeconds(List<Response> phaseResponses) {
        Map<Long, List<Response>> byEnrollment = phaseResponses.stream()
                .collect(Collectors.groupingBy(r -> r.getEnrollment().getId()));

        List<Long> durations = byEnrollment.values().stream()
                .filter(responses -> responses.size() >= 2)
                .map(responses -> {
                    LocalDateTime min = responses.stream().map(Response::getSubmittedAt)
                            .min(Comparator.naturalOrder()).orElseThrow();
                    LocalDateTime max = responses.stream().map(Response::getSubmittedAt)
                            .max(Comparator.naturalOrder()).orElseThrow();
                    return Duration.between(min, max).getSeconds();
                })
                .toList();

        if (durations.isEmpty()) {
            return null;
        }
        return durations.stream().mapToLong(Long::longValue).average().orElse(0);
    }

    private double percentage(long part, long total) {
        if (total == 0) {
            return 0.0;
        }
        return Math.round(part * 10000.0 / total) / 100.0;
    }

    // --- Estadísticas descriptivas (pestaña "Resumen") ---
    //
    // A diferencia de getExperimentStats (operativo: inscritos, tasas de finalización), este
    // método calcula estadística real por pregunta: media/mediana/DE/asimetría/curtosis para
    // NUMBER/SCALE, frecuencias para MULTIPLE_CHOICE/BOOLEAN, y explota Question.attentionCheck
    // (hasta ahora guardado pero nunca usado) para dar una tasa de paso de calidad de dato.
    // Es común a cualquier designType: no depende de si el experimento tiene grupos o fases.
    public ExperimentOverviewStatsDTO getExperimentOverviewStats(Long experimentId, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to view stats for this experiment");
        }

        List<Enrollment> enrollments = enrollmentRepository.findByExperimentId(experimentId);
        long totalEnrollments = enrollments.size();
        long completedEnrollments = enrollments.stream()
                .filter(e -> e.getStatus() == EnrollmentStatus.COMPLETED).count();

        Map<Long, String> groupNameByEnrollmentId = new LinkedHashMap<>();
        for (Enrollment e : enrollments) {
            if (e.getGroup() != null) {
                groupNameByEnrollmentId.put(e.getId(), e.getGroup().getName());
            }
        }

        List<Response> allResponses = responseRepository.findByExperimentId(experimentId);
        Map<Long, List<Response>> responsesByQuestionId = allResponses.stream()
                .collect(Collectors.groupingBy(r -> r.getQuestion().getId()));

        List<Phase> phases = phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(experimentId);

        List<QuestionOverviewStatsDTO> questionStats = new ArrayList<>();
        List<AttentionCheckQuestionResultDTO> attentionResults = new ArrayList<>();

        for (Phase phase : phases) {
            List<Question> questions = questionRepository.findByPhaseIdOrderByQuestionOrderAsc(phase.getId());
            for (Question question : questions) {
                List<Response> responses = responsesByQuestionId.getOrDefault(question.getId(), List.of());
                questionStats.add(questionStats(question, phase, responses, groupNameByEnrollmentId, totalEnrollments));

                if (question.isAttentionCheck()) {
                    attentionResults.add(attentionCheckResult(question, responses));
                }
            }
        }

        AttentionCheckSummaryDTO attentionSummary = attentionSummary(attentionResults);
        BaselineEquivalenceSummaryDTO baselineEquivalence = baselineEquivalence(
                phases, groupNameByEnrollmentId, responsesByQuestionId);

        return new ExperimentOverviewStatsDTO(totalEnrollments, completedEnrollments, questionStats,
                attentionSummary, baselineEquivalence);
    }

    // Equivalencia de línea base: ¿los grupos partían igual antes de cualquier manipulación?
    // Solo tiene sentido si hay grupos y una fase inicial con preguntas numéricas que sirvan de
    // covariable. Si no se cumple alguna condición, se devuelve applicable=false con el motivo
    // (nunca se omite el campo sin más: el frontend lee "reason" para explicarlo, no lo adivina).
    private BaselineEquivalenceSummaryDTO baselineEquivalence(List<Phase> phases,
                                                               Map<Long, String> groupNameByEnrollmentId,
                                                               Map<Long, List<Response>> responsesByQuestionId) {
        long distinctGroups = groupNameByEnrollmentId.values().stream().distinct().count();
        if (distinctGroups < 2) {
            return BaselineEquivalenceSummaryDTO.notApplicable(
                    "Este experimento no tiene al menos dos grupos definidos.");
        }
        if (phases.isEmpty()) {
            return BaselineEquivalenceSummaryDTO.notApplicable("Este experimento no tiene fases definidas.");
        }

        Phase fasesInicial = phases.get(0);
        List<Question> preguntasNumericas = questionRepository
                .findByPhaseIdOrderByQuestionOrderAsc(fasesInicial.getId()).stream()
                .filter(q -> q.getType() == QuestionType.NUMBER || q.getType() == QuestionType.SCALE)
                .toList();

        if (preguntasNumericas.isEmpty()) {
            return BaselineEquivalenceSummaryDTO.notApplicable(
                    "La fase inicial (" + fasesInicial.getName() + ") no tiene preguntas numéricas que sirvan de línea base.");
        }

        List<BaselineEquivalenceItemDTO> comparisons = new ArrayList<>();
        for (Question question : preguntasNumericas) {
            List<Response> responses = responsesByQuestionId.getOrDefault(question.getId(), List.of());
            Map<String, List<Response>> byGroup = groupResponses(responses, groupNameByEnrollmentId);
            List<String> groupNames = byGroup.keySet().stream().sorted().toList();

            for (int i = 0; i < groupNames.size(); i++) {
                for (int j = i + 1; j < groupNames.size(); j++) {
                    String groupA = groupNames.get(i);
                    String groupB = groupNames.get(j);
                    NumericSummaryDTO summaryA = numericSummary(byGroup.get(groupA).stream()
                            .map(Response::getNumericValue).filter(v -> v != null).toList());
                    NumericSummaryDTO summaryB = numericSummary(byGroup.get(groupB).stream()
                            .map(Response::getNumericValue).filter(v -> v != null).toList());

                    // Con menos de 2 respuestas por grupo no hay desviación típica: sin datos
                    // suficientes todavía para juzgar el balance, así que se omite el par (no se
                    // informa un resultado engañoso en vez de "no hay dato").
                    if (summaryA.stdDev() == null || summaryB.stdDev() == null) continue;

                    Double smd = standardizedMeanDifference(summaryA, summaryB);
                    boolean balanced = smd != null && Math.abs(smd) < 0.25;

                    comparisons.add(new BaselineEquivalenceItemDTO(question.getId(), question.getText(),
                            groupA, groupB, summaryA.mean(), summaryB.mean(), smd, balanced));
                }
            }
        }

        if (comparisons.isEmpty()) {
            return BaselineEquivalenceSummaryDTO.notApplicable(
                    "Aún no hay suficientes respuestas por grupo en la fase inicial para comparar.");
        }
        return new BaselineEquivalenceSummaryDTO(true, null, comparisons);
    }

    // d de Cohen con desviación típica combinada (pooled), la forma estándar de expresar una
    // diferencia de medias entre dos grupos independientes en unidades comparables.
    private Double standardizedMeanDifference(NumericSummaryDTO a, NumericSummaryDTO b) {
        long nA = a.n();
        long nB = b.n();
        if (nA < 2 || nB < 2) return null;
        double pooledVariance = ((nA - 1) * Math.pow(a.stdDev(), 2) + (nB - 1) * Math.pow(b.stdDev(), 2))
                / (nA + nB - 2.0);
        double pooledSd = Math.sqrt(pooledVariance);
        if (pooledSd == 0) return null;
        return round((a.mean() - b.mean()) / pooledSd);
    }

    private QuestionOverviewStatsDTO questionStats(Question question, Phase phase, List<Response> responses,
                                                    Map<Long, String> groupNameByEnrollmentId, long totalEnrollments) {
        QuestionType type = question.getType();
        NumericSummaryDTO overallNumeric = null;
        Map<String, NumericSummaryDTO> numericByGroup = Map.of();
        Map<String, Long> overallFrequencies = null;
        Map<String, Map<String, Long>> frequenciesByGroup = Map.of();

        if (type == QuestionType.NUMBER || type == QuestionType.SCALE) {
            overallNumeric = numericSummary(responses.stream()
                    .map(Response::getNumericValue).filter(v -> v != null).toList());
            numericByGroup = groupResponses(responses, groupNameByEnrollmentId).entrySet().stream()
                    .collect(Collectors.toMap(Map.Entry::getKey,
                            e -> numericSummary(e.getValue().stream()
                                    .map(Response::getNumericValue).filter(v -> v != null).toList()),
                            (a, b) -> a, LinkedHashMap::new));
        } else if (type == QuestionType.MULTIPLE_CHOICE || type == QuestionType.BOOLEAN) {
            overallFrequencies = frequencies(responses, type);
            frequenciesByGroup = groupResponses(responses, groupNameByEnrollmentId).entrySet().stream()
                    .collect(Collectors.toMap(Map.Entry::getKey,
                            e -> frequencies(e.getValue(), type),
                            (a, b) -> a, LinkedHashMap::new));
        }

        long missingCount = Math.max(0, totalEnrollments - responses.size());
        double missingRate = percentage(missingCount, totalEnrollments);

        return new QuestionOverviewStatsDTO(question.getId(), question.getText(), type,
                phase.getId(), phase.getName(), responses.size(), totalEnrollments,
                missingCount, missingRate,
                overallNumeric, numericByGroup, overallFrequencies, frequenciesByGroup);
    }

    private Map<String, List<Response>> groupResponses(List<Response> responses, Map<Long, String> groupNameByEnrollmentId) {
        Map<String, List<Response>> byGroup = new LinkedHashMap<>();
        for (Response r : responses) {
            String groupName = groupNameByEnrollmentId.get(r.getEnrollment().getId());
            if (groupName == null) continue;
            byGroup.computeIfAbsent(groupName, k -> new ArrayList<>()).add(r);
        }
        return byGroup;
    }

    private NumericSummaryDTO numericSummary(List<Integer> values) {
        long n = values.size();
        if (n == 0) {
            return new NumericSummaryDTO(0, null, null, null, null, null, null, null, 0);
        }
        DescriptiveStatistics stats = new DescriptiveStatistics();
        values.forEach(v -> stats.addValue(v));

        Double stdDev = n >= 2 ? round(stats.getStandardDeviation()) : null;
        Double skewness = n >= 3 ? round(stats.getSkewness()) : null;
        Double kurtosis = n >= 4 ? round(stats.getKurtosis()) : null;
        long outlierCount = n >= 4 ? countOutliers(stats) : 0;

        return new NumericSummaryDTO(n, round(stats.getMean()), round(stats.getPercentile(50)),
                stdDev, round(stats.getMin()), round(stats.getMax()), skewness, kurtosis, outlierCount);
    }

    // Regla de Tukey: fuera de [Q1 - 1.5·RIC, Q3 + 1.5·RIC]. Requiere n>=4 para que los cuartiles
    // sean mínimamente estables; por debajo de eso no se reportan outliers (no "cero outliers",
    // sino "no evaluado" — de ahí que la llamada quede condicionada a n>=4 en numericSummary).
    private long countOutliers(DescriptiveStatistics stats) {
        double q1 = stats.getPercentile(25);
        double q3 = stats.getPercentile(75);
        double iqr = q3 - q1;
        double lower = q1 - 1.5 * iqr;
        double upper = q3 + 1.5 * iqr;
        long count = 0;
        for (double v : stats.getValues()) {
            if (v < lower || v > upper) count++;
        }
        return count;
    }

    private Map<String, Long> frequencies(List<Response> responses, QuestionType type) {
        Map<String, Long> freq = new LinkedHashMap<>();
        for (Response r : responses) {
            String value = type == QuestionType.BOOLEAN
                    ? (r.getBooleanValue() != null ? r.getBooleanValue().toString() : null)
                    : r.getTextValue();
            if (value == null) continue;
            freq.merge(value, 1L, Long::sum);
        }
        return freq;
    }

    // Compara la respuesta dada con Question.expectedAnswer. Es la primera vez que se usa este
    // campo del modelo: hasta ahora se guardaba al crear la pregunta y no se leía en ningún sitio.
    private AttentionCheckQuestionResultDTO attentionCheckResult(Question question, List<Response> responses) {
        String expected = question.getExpectedAnswer();
        long correct = 0;
        for (Response r : responses) {
            if (isCorrectAnswer(question.getType(), r, expected)) {
                correct++;
            }
        }
        long total = responses.size();
        return new AttentionCheckQuestionResultDTO(question.getId(), question.getText(), total, correct,
                percentage(correct, total));
    }

    private boolean isCorrectAnswer(QuestionType type, Response response, String expected) {
        if (expected == null) return false;
        String given = switch (type) {
            case NUMBER, SCALE -> response.getNumericValue() != null ? response.getNumericValue().toString() : null;
            case BOOLEAN -> response.getBooleanValue() != null ? response.getBooleanValue().toString() : null;
            case TEXT, MULTIPLE_CHOICE -> response.getTextValue();
        };
        return given != null && given.trim().equalsIgnoreCase(expected.trim());
    }

    private AttentionCheckSummaryDTO attentionSummary(List<AttentionCheckQuestionResultDTO> results) {
        long totalResponses = results.stream().mapToLong(AttentionCheckQuestionResultDTO::responses).sum();
        long totalCorrect = results.stream().mapToLong(AttentionCheckQuestionResultDTO::correct).sum();
        return new AttentionCheckSummaryDTO(results.size(), totalResponses, totalCorrect,
                percentage(totalCorrect, totalResponses), results);
    }

    private Double round(double value) {
        if (Double.isNaN(value)) return null;
        return Math.round(value * 100.0) / 100.0;
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    // --- Comparaciones (Bloque III): t-test, ANOVA, TOST ---
    //
    // A diferencia de /stats/overview, esto SÍ depende del designType: el tipo de contraste
    // adecuado (grupos independientes vs. medidas repetidas) no es el mismo para todos los
    // diseños, y para algunos (CROSS_SECTIONAL, LONGITUDINAL) esta pregunta no aplica en absoluto.
    public ExperimentComparisonsDTO getExperimentComparisons(Long experimentId, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to view stats for this experiment");
        }

        DesignType designType = experiment.getDesignType();
        if (designType == null) {
            return ExperimentComparisonsDTO.notApplicable("Este experimento no tiene un tipo de diseño definido.");
        }

        List<Enrollment> enrollments = enrollmentRepository.findByExperimentId(experimentId);
        Map<Long, String> groupNameByEnrollmentId = new LinkedHashMap<>();
        for (Enrollment e : enrollments) {
            if (e.getGroup() != null) {
                groupNameByEnrollmentId.put(e.getId(), e.getGroup().getName());
            }
        }

        List<Response> allResponses = responseRepository.findByExperimentId(experimentId);
        Map<Long, List<Response>> responsesByQuestionId = allResponses.stream()
                .collect(Collectors.groupingBy(r -> r.getQuestion().getId()));

        List<Phase> phases = phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(experimentId);

        return switch (designType) {
            case BETWEEN_SUBJECTS -> compareBetweenSubjects(phases, groupNameByEnrollmentId, responsesByQuestionId);
            case MIXED_SUBJECTS -> ExperimentComparisonsDTO.notApplicable(
                    "Use /stats/mixed para analizar conjuntamente grupo, condicion y momento.");
            case FACTORIAL_2X2 -> ExperimentComparisonsDTO.notApplicable(
                    "Use /api/factorial-designs/experiments/{id}/analysis para efectos e interaccion.");
            case WITHIN_SUBJECTS -> comparePaired(phases, responsesByQuestionId,
                    "Esta comparación por ahora solo soporta experimentos WITHIN_SUBJECTS de exactamente 2 "
                            + "condiciones; con 3 o más se necesita un ANOVA de medidas repetidas, todavía no implementado.");
            case PRETEST_POSTTEST -> comparePaired(phases, responsesByQuestionId,
                    "Este experimento PRETEST_POSTTEST no tiene exactamente 2 fases (pretest y postest).");
            case CROSS_SECTIONAL -> ExperimentComparisonsDTO.notApplicable(
                    "CROSS_SECTIONAL no tiene condiciones asignadas por el investigador: use /stats/relationships "
                            + "(correlación/regresión) en su lugar.");
            case LONGITUDINAL -> ExperimentComparisonsDTO.notApplicable(
                    "En un diseño LONGITUDINAL la comparación entre grupos se resuelve dentro del modelo "
                            + "multinivel (/stats/longitudinal), no como un contraste aparte.");
        };
    }

    private ExperimentComparisonsDTO compareBetweenSubjects(List<Phase> phases,
                                                             Map<Long, String> groupNameByEnrollmentId,
                                                             Map<Long, List<Response>> responsesByQuestionId) {
        if (groupNameByEnrollmentId.values().stream().distinct().count() < 2) {
            return ExperimentComparisonsDTO.notApplicable("Este experimento no tiene al menos dos grupos con participantes.");
        }

        List<ComparisonResultDTO> comparisons = new ArrayList<>();
        for (Phase phase : phases) {
            if (phase.getGroup() != null && phase.getMeasurementKey() != null
                    && !phase.getMeasurementKey().isBlank()) {
                continue;
            }
            List<Question> preguntasNumericas = questionRepository.findByPhaseIdOrderByQuestionOrderAsc(phase.getId())
                    .stream().filter(q -> q.getType() == QuestionType.NUMBER || q.getType() == QuestionType.SCALE)
                    .toList();

            for (Question question : preguntasNumericas) {
                List<Response> responses = responsesByQuestionId.getOrDefault(question.getId(), List.of());
                Map<String, List<Response>> byGroup = groupResponses(responses, groupNameByEnrollmentId);
                List<String> groupNames = byGroup.keySet().stream()
                        .filter(g -> numericValues(byGroup.get(g)).size() >= 2)
                        .sorted().toList();

                if (groupNames.size() == 2) {
                    comparisons.add(independentTTest(question,
                            groupNames.get(0), numericValues(byGroup.get(groupNames.get(0))),
                            groupNames.get(1), numericValues(byGroup.get(groupNames.get(1)))));
                } else if (groupNames.size() >= 3) {
                    comparisons.add(oneWayAnova(question, groupNames, byGroup));
                }
            }
        }

        Map<String, List<Phase>> phasesByMeasurement = phases.stream()
                .filter(p -> p.getGroup() != null && p.getMeasurementKey() != null
                        && !p.getMeasurementKey().isBlank())
                .collect(Collectors.groupingBy(p -> p.getMeasurementKey().trim().toUpperCase(Locale.ROOT),
                        LinkedHashMap::new, Collectors.toList()));

        for (Map.Entry<String, List<Phase>> entry : phasesByMeasurement.entrySet()) {
            Map<String, List<Question>> questionsBySlot = new LinkedHashMap<>();
            for (Phase phase : entry.getValue()) {
                for (Question question : questionRepository.findByPhaseIdOrderByQuestionOrderAsc(phase.getId())) {
                    if (question.getType() != QuestionType.NUMBER && question.getType() != QuestionType.SCALE) continue;
                    String normalizedText = question.getText().trim().toLowerCase(Locale.ROOT);
                    String slot = question.getQuestionOrder() + ":" + question.getType() + ":" + normalizedText;
                    questionsBySlot.computeIfAbsent(slot, ignored -> new ArrayList<>()).add(question);
                }
            }

            for (List<Question> equivalentQuestions : questionsBySlot.values()) {
                if (equivalentQuestions.size() < 2) continue;
                List<Response> responses = equivalentQuestions.stream()
                        .flatMap(q -> responsesByQuestionId.getOrDefault(q.getId(), List.of()).stream())
                        .toList();
                Map<String, List<Response>> byGroup = groupResponses(responses, groupNameByEnrollmentId);
                List<String> groupNames = byGroup.keySet().stream()
                        .filter(g -> numericValues(byGroup.get(g)).size() >= 2)
                        .sorted().toList();
                Question representative = equivalentQuestions.get(0);
                ComparisonResultDTO result = null;
                if (groupNames.size() == 2) {
                    result = independentTTest(representative,
                            groupNames.get(0), numericValues(byGroup.get(groupNames.get(0))),
                            groupNames.get(1), numericValues(byGroup.get(groupNames.get(1))));
                } else if (groupNames.size() >= 3) {
                    result = oneWayAnova(representative, groupNames, byGroup);
                }
                if (result != null) comparisons.add(withMeasurementKey(result, entry.getKey()));
            }
        }

        if (comparisons.isEmpty()) {
            return ExperimentComparisonsDTO.notApplicable(
                    "Ninguna pregunta numérica tiene todavía respuestas de al menos dos grupos.");
        }
        return new ExperimentComparisonsDTO(true, null, comparisons);
    }

    public ExperimentMixedAnalysisDTO getMixedAnalysis(Long experimentId, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to view stats for this experiment");
        }
        if (experiment.getDesignType() != DesignType.MIXED_SUBJECTS) {
            return ExperimentMixedAnalysisDTO.notApplicable("Este endpoint solo aplica a MIXED_SUBJECTS.");
        }

        Map<MixedCellKey, DescriptiveStatistics> values = new LinkedHashMap<>();
        for (Response response : responseRepository.findByExperimentId(experimentId)) {
            if (response.getStudyEvent() == null || response.getNumericValue() == null
                    || response.getEnrollment().getGroup() == null) continue;
            Phase phase = response.getStudyEvent().getPhase();
            String measurement = phase.getMeasurementKey() != null ? phase.getMeasurementKey() : phase.getName();
            FactorLevel condition = response.getStudyEvent().getWithinLevel();
            MixedCellKey key = new MixedCellKey(measurement, response.getQuestion().getText(),
                    response.getEnrollment().getGroup().getName(), condition.getCode(), condition.getName());
            values.computeIfAbsent(key, ignored -> new DescriptiveStatistics())
                    .addValue(response.getNumericValue());
        }
        if (values.isEmpty()) {
            return ExperimentMixedAnalysisDTO.notApplicable("Todavia no hay respuestas numericas asociadas a eventos mixtos.");
        }

        List<MixedCellStatsDTO> cells = values.entrySet().stream().map(entry -> {
            MixedCellKey k = entry.getKey();
            DescriptiveStatistics s = entry.getValue();
            return new MixedCellStatsDTO(k.measurementKey(), k.questionText(), k.groupName(),
                    k.conditionCode(), k.conditionName(), s.getN(), round2(s.getMean()),
                    s.getN() > 1 ? round2(s.getStandardDeviation()) : null);
        }).toList();

        Map<MixedOutcomeKey, List<MixedCellStatsDTO>> byOutcome = cells.stream().collect(Collectors.groupingBy(
                c -> new MixedOutcomeKey(c.measurementKey(), c.questionText()), LinkedHashMap::new, Collectors.toList()));
        List<MixedInteractionContrastDTO> interactions = new ArrayList<>();
        for (Map.Entry<MixedOutcomeKey, List<MixedCellStatsDTO>> entry : byOutcome.entrySet()) {
            List<String> groups = entry.getValue().stream().map(MixedCellStatsDTO::groupName).distinct().sorted().toList();
            List<String> conditions = entry.getValue().stream().map(MixedCellStatsDTO::conditionCode).distinct().sorted().toList();
            if (groups.size() != 2 || conditions.size() != 2) continue;
            Map<String, Double> means = entry.getValue().stream().collect(Collectors.toMap(
                    c -> c.groupName() + "\u0000" + c.conditionCode(), MixedCellStatsDTO::mean, (a, b) -> a));
            Double g1c1 = means.get(groups.get(0) + "\u0000" + conditions.get(0));
            Double g1c2 = means.get(groups.get(0) + "\u0000" + conditions.get(1));
            Double g2c1 = means.get(groups.get(1) + "\u0000" + conditions.get(0));
            Double g2c2 = means.get(groups.get(1) + "\u0000" + conditions.get(1));
            if (g1c1 != null && g1c2 != null && g2c1 != null && g2c2 != null) {
                interactions.add(new MixedInteractionContrastDTO(entry.getKey().measurementKey(),
                        entry.getKey().questionText(), groups, conditions,
                        round2((g2c2 - g2c1) - (g1c2 - g1c1))));
            }
        }
        return new ExperimentMixedAnalysisDTO(true,
                "Descriptivos por celda y diferencia de diferencias; la inferencia requiere un modelo mixto validado.",
                cells, interactions);
    }

    private record MixedCellKey(String measurementKey, String questionText, String groupName,
                                String conditionCode, String conditionName) {}
    private record MixedOutcomeKey(String measurementKey, String questionText) {}

    private ComparisonResultDTO withMeasurementKey(ComparisonResultDTO result, String measurementKey) {
        return new ComparisonResultDTO(result.comparisonType(), result.questionText(), measurementKey,
                result.groupNames(), result.means(), result.testStatistic(), result.df1(), result.df2(),
                result.pValue(), result.effectSize(), result.effectSizeType(), result.effectSizeCiLower(),
                result.effectSizeCiUpper(), result.tost(), result.outlierWarning());
    }

    // Cubre tanto WITHIN_SUBJECTS (2 condiciones) como PRETEST_POSTTEST (pretest/postest): en
    // ambos casos son exactamente 2 fases y la misma persona (enrollment) responde en las dos, así
    // que la comparación es un t-test pareado. Se emparejan las preguntas numéricas de cada fase
    // por posición (questionOrder): asume que el investigador construyó ambas fases en paralelo
    // (misma pregunta, mismo orden), que es el patrón esperado en estos dos diseños.
    private ExperimentComparisonsDTO comparePaired(List<Phase> phases, Map<Long, List<Response>> responsesByQuestionId,
                                                    String reasonIfNotTwoPhases) {
        if (phases.size() != 2) {
            return ExperimentComparisonsDTO.notApplicable(reasonIfNotTwoPhases);
        }

        List<Question> preguntasA = questionRepository.findByPhaseIdOrderByQuestionOrderAsc(phases.get(0).getId())
                .stream().filter(q -> q.getType() == QuestionType.NUMBER || q.getType() == QuestionType.SCALE).toList();
        List<Question> preguntasB = questionRepository.findByPhaseIdOrderByQuestionOrderAsc(phases.get(1).getId())
                .stream().filter(q -> q.getType() == QuestionType.NUMBER || q.getType() == QuestionType.SCALE).toList();

        int pares = Math.min(preguntasA.size(), preguntasB.size());
        if (pares == 0) {
            return ExperimentComparisonsDTO.notApplicable(
                    "Ninguna de las dos fases tiene preguntas numéricas que emparejar.");
        }

        List<ComparisonResultDTO> comparisons = new ArrayList<>();
        for (int i = 0; i < pares; i++) {
            Question qA = preguntasA.get(i);
            Question qB = preguntasB.get(i);

            Map<Long, Integer> valoresA = valuesByEnrollment(responsesByQuestionId.getOrDefault(qA.getId(), List.of()));
            Map<Long, Integer> valoresB = valuesByEnrollment(responsesByQuestionId.getOrDefault(qB.getId(), List.of()));

            // Solo entran las inscripciones con respuesta en AMBAS fases para este par de
            // preguntas: matchedValuesA[k] y matchedValuesB[k] son siempre la misma inscripción.
            List<Integer> matchedValuesA = new ArrayList<>();
            List<Integer> matchedValuesB = new ArrayList<>();
            for (Long enrollmentId : valoresA.keySet()) {
                if (valoresB.containsKey(enrollmentId)) {
                    matchedValuesA.add(valoresA.get(enrollmentId));
                    matchedValuesB.add(valoresB.get(enrollmentId));
                }
            }

            if (matchedValuesA.size() >= 2) {
                comparisons.add(pairedTTest(qA, phases.get(0).getName(), phases.get(1).getName(),
                        matchedValuesA, matchedValuesB));
            }
        }

        if (comparisons.isEmpty()) {
            return ExperimentComparisonsDTO.notApplicable(
                    "Todavía no hay suficientes participantes con respuesta en ambas fases para comparar.");
        }
        return new ExperimentComparisonsDTO(true, null, comparisons);
    }

    private Map<Long, Integer> valuesByEnrollment(List<Response> responses) {
        Map<Long, Integer> map = new LinkedHashMap<>();
        for (Response r : responses) {
            if (r.getNumericValue() != null) {
                map.put(r.getEnrollment().getId(), r.getNumericValue());
            }
        }
        return map;
    }

    private List<Integer> numericValues(List<Response> responses) {
        return responses.stream().map(Response::getNumericValue).filter(v -> v != null).toList();
    }

    private DescriptiveStatistics toStats(List<Integer> values) {
        DescriptiveStatistics stats = new DescriptiveStatistics();
        values.forEach(v -> stats.addValue(v));
        return stats;
    }

    // Fase 10 ("multiverse" simplificado): en vez de recalcular cada comparación bajo
    // especificaciones alternativas (con/sin outliers, distintas reglas de exclusión...), lo cual
    // exigiría duplicar toda esta lógica de tests, solo se avisa cuando ALGUNO de los grupos/
    // condiciones implicados tiene outliers (regla de Tukey, ya calculados vía numericSummary) —
    // una señal de "revisa esto a mano", no un re-análisis automático completo.
    private String outlierWarningFor(NumericSummaryDTO... summaries) {
        boolean hayOutliers = Arrays.stream(summaries).anyMatch(s -> s.outlierCount() > 0);
        return hayOutliers
                ? "Hay posibles valores atípicos (regla de Tukey) en los datos implicados: revisa si el resultado es sensible a excluirlos."
                : null;
    }

    // Prueba t de Student para dos muestras independientes (varianzas agrupadas/pooled), con d de
    // Cohen y su intervalo de confianza al 95% (aproximación de Hedges & Olkin para el error
    // típico de d), más un TOST con límite de equivalencia por defecto de d=0.2.
    private ComparisonResultDTO independentTTest(Question question, String groupA, List<Integer> valuesA,
                                                  String groupB, List<Integer> valuesB) {
        DescriptiveStatistics statsA = toStats(valuesA);
        DescriptiveStatistics statsB = toStats(valuesB);
        long nA = statsA.getN();
        long nB = statsB.getN();
        double meanA = statsA.getMean();
        double meanB = statsB.getMean();
        double pooledVar = ((nA - 1) * statsA.getVariance() + (nB - 1) * statsB.getVariance()) / (nA + nB - 2.0);
        double pooledSd = Math.sqrt(pooledVar);
        double se = Math.sqrt(pooledVar * (1.0 / nA + 1.0 / nB));
        double df = nA + nB - 2.0;
        TDistribution tDist = new TDistribution(df);

        // Cuando pooledSd == 0 (ambos grupos sin ninguna variabilidad interna, p. ej. todos sus
        // integrantes respondieron el mismo valor) tanto el t clásico (diferencia de medias /
        // error estándar) como d de Cohen divergen a +-infinito, porque ambos dividen por una
        // desviación típica nula. round2(Infinity) los convertiría en números sin sentido
        // (Long.MAX_VALUE / 100 = 9.22e16), y fijar d en 0 (como hacía antes esta función) sería
        // aún peor: afirmaría "sin efecto" justo en el caso con la separación más extrema
        // posible entre grupos. Se dejan en null (no hay un valor finito que reportar) salvo que
        // tampoco haya diferencia de medias, en cuyo caso sí es un 0 / no-efecto genuino.
        Double t;
        Double pValue;
        Double d;
        Double effectCiLower;
        Double effectCiUpper;
        if (pooledSd == 0) {
            boolean sameMean = meanA == meanB;
            t = sameMean ? 0.0 : null;
            pValue = sameMean ? 1.0 : 0.0;
            d = sameMean ? 0.0 : null;
            effectCiLower = null;
            effectCiUpper = null;
        } else {
            double rawT = (meanA - meanB) / se;
            t = round2(rawT);
            pValue = round2(2 * (1 - tDist.cumulativeProbability(Math.abs(rawT))));
            double rawD = (meanA - meanB) / pooledSd;
            d = round2(rawD);
            double seD = Math.sqrt((nA + nB) / (double) (nA * nB) + (rawD * rawD) / (2.0 * (nA + nB)));
            double tCrit = tDist.inverseCumulativeProbability(0.975);
            effectCiLower = round2(rawD - tCrit * seD);
            effectCiUpper = round2(rawD + tCrit * seD);
        }

        TostResultDTO tost = pooledSd > 0 ? tost(meanA - meanB, se, df, pooledSd) : null;
        String outlierWarning = outlierWarningFor(numericSummary(valuesA), numericSummary(valuesB));

        return new ComparisonResultDTO("INDEPENDENT_T_TEST", question.getText(), null, List.of(groupA, groupB),
                List.of(round2(meanA), round2(meanB)), t, df, null, pValue,
                d, "COHEN_D", effectCiLower, effectCiUpper, tost, outlierWarning);
    }

    // ANOVA de un factor (3+ grupos independientes): F de Fisher-Snedecor y eta² parcial. No se
    // calcula un intervalo de confianza para eta² (exigiría la distribución F no central) ni
    // comparaciones post-hoc corregidas: quedan para una fase posterior.
    private ComparisonResultDTO oneWayAnova(Question question, List<String> groupNames,
                                             Map<String, List<Response>> byGroup) {
        List<DescriptiveStatistics> porGrupo = groupNames.stream()
                .map(g -> toStats(numericValues(byGroup.get(g)))).toList();

        long nTotal = porGrupo.stream().mapToLong(DescriptiveStatistics::getN).sum();
        double granMean = porGrupo.stream().mapToDouble(s -> s.getMean() * s.getN()).sum() / nTotal;

        double ssBetween = porGrupo.stream()
                .mapToDouble(s -> s.getN() * Math.pow(s.getMean() - granMean, 2)).sum();
        double ssWithin = porGrupo.stream()
                .mapToDouble(s -> (s.getN() - 1) * s.getVariance()).sum();

        double dfBetween = groupNames.size() - 1.0;
        double dfWithin = nTotal - groupNames.size();
        double msBetween = ssBetween / dfBetween;
        double msWithin = ssWithin / dfWithin;
        double f = msBetween / msWithin;

        double pValue = 1 - new FDistribution(dfBetween, dfWithin).cumulativeProbability(f);
        double etaSquared = ssBetween / (ssBetween + ssWithin);

        List<Double> means = porGrupo.stream().map(s -> round2(s.getMean())).toList();
        String outlierWarning = outlierWarningFor(groupNames.stream()
                .map(g -> numericSummary(numericValues(byGroup.get(g)))).toArray(NumericSummaryDTO[]::new));

        return new ComparisonResultDTO("ONE_WAY_ANOVA", question.getText(), null, groupNames, means,
                round2(f), dfBetween, dfWithin, round2(pValue), round2(etaSquared),
                "PARTIAL_ETA_SQUARED", null, null, null, outlierWarning);
    }

    // t pareado (misma persona medida dos veces): d_z de Cohen (media de las diferencias entre
    // la DE de las diferencias) y su IC aproximado convirtiendo el IC de la diferencia de medias
    // a unidades de d. TOST con el mismo límite por defecto (d=0.2) que en el caso independiente.
    private ComparisonResultDTO pairedTTest(Question question, String labelA, String labelB,
                                             List<Integer> valuesA, List<Integer> valuesB) {
        DescriptiveStatistics statsA = toStats(valuesA);
        DescriptiveStatistics diffs = new DescriptiveStatistics();
        for (int i = 0; i < valuesA.size(); i++) {
            diffs.addValue(valuesB.get(i) - valuesA.get(i));
        }
        DescriptiveStatistics statsB = toStats(valuesB);

        long n = diffs.getN();
        double meanDiff = diffs.getMean();
        double sdDiff = diffs.getStandardDeviation();
        double se = sdDiff / Math.sqrt(n);
        double df = n - 1.0;
        TDistribution tDist = new TDistribution(df);

        // Cuando sdDiff == 0 (la diferencia entre condiciones es exactamente la misma para
        // todos los participantes, es decir, la variabilidad dentro de sujeto es nula) tanto el
        // t de Student clásico (media / error estándar) como d_z de Cohen (media / DE de las
        // diferencias) divergen a +-infinito, porque ambos dividen por una desviación típica
        // nula. round2(Infinity) los convertiría en números sin sentido (Long.MAX_VALUE / 100 =
        // 9.22e16), y fijar dz en 0 (como hacía antes esta función) sería aún peor: afirmaría
        // "sin efecto" justo en el caso con la evidencia más fuerte posible de un efecto. Se
        // dejan en null (no hay un valor finito que reportar) salvo que la propia diferencia
        // media también sea 0, en cuyo caso sí es un 0 / no-efecto genuino.
        Double t;
        Double pValue;
        Double dz;
        Double effectCiLower;
        Double effectCiUpper;
        if (sdDiff == 0) {
            boolean noDiff = meanDiff == 0;
            t = noDiff ? 0.0 : null;
            pValue = noDiff ? 1.0 : 0.0;
            dz = noDiff ? 0.0 : null;
            effectCiLower = null;
            effectCiUpper = null;
        } else {
            double rawT = meanDiff / se;
            t = round2(rawT);
            pValue = round2(2 * (1 - tDist.cumulativeProbability(Math.abs(rawT))));
            double rawDz = meanDiff / sdDiff;
            dz = round2(rawDz);
            double tCrit = tDist.inverseCumulativeProbability(0.975);
            double ciLowerDiff = meanDiff - tCrit * se;
            double ciUpperDiff = meanDiff + tCrit * se;
            effectCiLower = round2(ciLowerDiff / sdDiff);
            effectCiUpper = round2(ciUpperDiff / sdDiff);
        }

        TostResultDTO tost = sdDiff > 0 ? tost(meanDiff, se, df, sdDiff) : null;
        // Para pareado, el outlier relevante no es un valor bruto sino una diferencia (cambio)
        // atípica: alguien que cambió mucho más o menos que el resto.
        long outlierDiffs = n >= 4 ? countOutliers(diffs) : 0;
        String outlierWarning = outlierDiffs > 0
                ? "Hay diferencias atípicas entre participantes (regla de Tukey): revisa si el resultado es sensible a excluirlas."
                : null;

        return new ComparisonResultDTO("PAIRED_T_TEST", question.getText(), null, List.of(labelA, labelB),
                List.of(round2(statsA.getMean()), round2(statsB.getMean())), t, df, null,
                pValue, dz, "COHEN_D", effectCiLower, effectCiUpper, tost, outlierWarning);
    }

    // TOST (two one-sided tests): equivalente cuando ambos p-valores unilaterales están por
    // debajo de 0.05. El límite (bound) se expresa en d de Cohen (0.2, efecto pequeño) y se
    // convierte a unidades brutas multiplicándolo por la desviación típica relevante (pooled o de
    // las diferencias, según el caso) para poder compararlo con la diferencia de medias observada.
    private TostResultDTO tost(double meanDiff, double se, double df, double sdForBound) {
        double boundD = 0.2;
        double boundRaw = boundD * sdForBound;
        TDistribution tDist = new TDistribution(df);

        double tUpper = (meanDiff - boundRaw) / se;
        double tLower = (meanDiff + boundRaw) / se;
        double pUpperTest = tDist.cumulativeProbability(tUpper);
        double pLowerTest = 1 - tDist.cumulativeProbability(tLower);
        boolean equivalent = Math.max(pUpperTest, pLowerTest) < 0.05;

        return new TostResultDTO(boundD, round2(pLowerTest), round2(pUpperTest), equivalent);
    }

    // --- Fiabilidad (Fase 4): alfa de Cronbach, correlación ítem-total, puntuación compuesta ---
    //
    // A diferencia de /stats/overview y /stats/comparisons, esto depende de que el investigador
    // haya definido explícitamente una o más MeasurementScale (POST /{experimentId}/scales): el
    // backend no puede adivinar qué preguntas SCALE comparten un mismo constructo psicométrico.
    // McDonald's omega queda deliberadamente fuera de esta fase: exige cargas factoriales de un
    // análisis factorial (CFA/EFA), que todavía no está implementado.
    public ExperimentReliabilityDTO getExperimentReliability(Long experimentId, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to view stats for this experiment");
        }

        List<MeasurementScale> scales = measurementScaleRepository.findByExperimentId(experimentId);
        if (scales.isEmpty()) {
            return ExperimentReliabilityDTO.notApplicable(
                    "Este experimento no tiene ninguna escala definida todavía. Defínela en la "
                            + "sección de escalas antes de consultar su fiabilidad.");
        }

        List<ScaleReliabilityDTO> results = scales.stream().map(this::scaleReliability).toList();
        return new ExperimentReliabilityDTO(true, null, results);
    }

    private ScaleReliabilityDTO scaleReliability(MeasurementScale scale) {
        List<ScaleItem> items = new ArrayList<>(scale.getItems()).stream()
                .sorted(Comparator.comparing(ScaleItem::getItemOrder))
                .toList();
        int k = items.size();
        List<Long> questionIds = items.stream().map(item -> item.getQuestion().getId()).toList();

        // Solo entran las inscripciones con respuesta en TODOS los ítems de la escala: el alfa de
        // Cronbach exige datos completos por fila (no imputa valores perdidos).
        Map<Long, Map<Long, Double>> valueByEnrollmentAndQuestion = new LinkedHashMap<>();
        for (ScaleItem item : items) {
            Question question = item.getQuestion();
            List<Response> responses = responseRepository.findByQuestionId(question.getId());
            for (Response r : responses) {
                if (r.getNumericValue() == null) continue;
                double scored = item.isReversed()
                        ? reverseScore(question, r.getNumericValue())
                        : r.getNumericValue();
                valueByEnrollmentAndQuestion
                        .computeIfAbsent(r.getEnrollment().getId(), id -> new LinkedHashMap<>())
                        .put(question.getId(), scored);
            }
        }

        List<double[]> completeRows = new ArrayList<>();
        for (Map<Long, Double> byQuestion : valueByEnrollmentAndQuestion.values()) {
            if (byQuestion.keySet().containsAll(questionIds)) {
                double[] row = new double[k];
                for (int i = 0; i < k; i++) {
                    row[i] = byQuestion.get(questionIds.get(i));
                }
                completeRows.add(row);
            }
        }

        long n = completeRows.size();
        Double alpha = null;
        List<Double> compositeScores = new ArrayList<>();
        List<ScaleItemStatDTO> itemStats = new ArrayList<>();

        // La puntuación compuesta (media de ítems) se calcula para cualquier fila completa, aunque
        // solo haya 1 respondiente: no depende de comparar entre participantes. Alfa de Cronbach y
        // la correlación ítem-total sí lo necesitan (exigen varianza entre respondientes), así que
        // esas dos se calculan aparte y quedan en null mientras no haya datos suficientes.
        double[][] columns = new double[k][(int) n];
        for (int row = 0; row < n; row++) {
            double sum = 0;
            for (int col = 0; col < k; col++) {
                double value = completeRows.get(row)[col];
                columns[col][row] = value;
                sum += value;
            }
            compositeScores.add(sum / k);
        }

        if (n >= 2) {
            double[] totals = new double[(int) n];
            for (int row = 0; row < n; row++) {
                totals[row] = compositeScores.get(row) * k;
            }

            double sumItemVariances = 0;
            for (int col = 0; col < k; col++) {
                sumItemVariances += variance(columns[col]);
            }
            double totalVariance = variance(totals);

            if (totalVariance != 0) {
                alpha = round2(((double) k / (k - 1)) * (1 - sumItemVariances / totalVariance));
            }

            for (int col = 0; col < k; col++) {
                double[] restTotal = new double[(int) n];
                for (int row = 0; row < n; row++) {
                    restTotal[row] = totals[row] - columns[col][row];
                }
                Double corr = null;
                if (n >= 3) {
                    corr = round2(pearson(columns[col], restTotal));
                }
                ScaleItem item = items.get(col);
                itemStats.add(new ScaleItemStatDTO(item.getQuestion().getId(), item.getQuestion().getText(),
                        item.isReversed(), corr));
            }
        } else {
            for (ScaleItem item : items) {
                itemStats.add(new ScaleItemStatDTO(item.getQuestion().getId(), item.getQuestion().getText(),
                        item.isReversed(), null));
            }
        }

        NumericSummaryDTO compositeSummary = numericSummaryFromDoubles(compositeScores);
        return new ScaleReliabilityDTO(scale.getId(), scale.getName(), k, n, alpha, itemStats, compositeSummary);
    }

    // reversed_value = min + max - valor: la forma estándar de invertir un ítem redactado en
    // sentido contrario al resto de la escala (p.ej. "No disfruto de esto" en una escala de
    // satisfacción). Sin minValue/maxValue definidos no se puede invertir con sentido; se devuelve
    // el valor bruto como límite conocido en vez de lanzar un error (edge case de datos, no de uso).
    private double reverseScore(Question question, int rawValue) {
        if (question.getMinValue() == null || question.getMaxValue() == null) {
            return rawValue;
        }
        return question.getMinValue() + question.getMaxValue() - rawValue;
    }

    // Varianza muestral (denominador n-1), calculada a mano por la misma razón que el resto de
    // fórmulas de este servicio: no arriesgar una llamada a una clase de Apache Commons Math que
    // no se puede verificar compilando en este entorno.
    private double variance(double[] values) {
        int n = values.length;
        if (n < 2) return 0;
        double mean = 0;
        for (double v : values) mean += v;
        mean /= n;
        double sumSq = 0;
        for (double v : values) sumSq += Math.pow(v - mean, 2);
        return sumSq / (n - 1);
    }

    // Correlación de Pearson calculada a mano (covarianza / producto de desviaciones típicas),
    // usada para la correlación ítem-total corregida (cada ítem contra la suma del resto).
    private double pearson(double[] x, double[] y) {
        int n = x.length;
        double meanX = 0, meanY = 0;
        for (int i = 0; i < n; i++) {
            meanX += x[i];
            meanY += y[i];
        }
        meanX /= n;
        meanY /= n;
        double cov = 0, sumSqX = 0, sumSqY = 0;
        for (int i = 0; i < n; i++) {
            cov += (x[i] - meanX) * (y[i] - meanY);
            sumSqX += Math.pow(x[i] - meanX, 2);
            sumSqY += Math.pow(y[i] - meanY, 2);
        }
        if (sumSqX == 0 || sumSqY == 0) return 0;
        return cov / Math.sqrt(sumSqX * sumSqY);
    }

    // Misma lógica que numericSummary(List<Integer>), pero para la puntuación compuesta (media de
    // ítems por participante), que es un double y no un entero bruto de Response.numericValue.
    private NumericSummaryDTO numericSummaryFromDoubles(List<Double> values) {
        long n = values.size();
        if (n == 0) {
            return new NumericSummaryDTO(0, null, null, null, null, null, null, null, 0);
        }
        DescriptiveStatistics stats = new DescriptiveStatistics();
        values.forEach(stats::addValue);

        Double stdDev = n >= 2 ? round(stats.getStandardDeviation()) : null;
        Double skewness = n >= 3 ? round(stats.getSkewness()) : null;
        Double kurtosis = n >= 4 ? round(stats.getKurtosis()) : null;
        long outlierCount = n >= 4 ? countOutliers(stats) : 0;

        return new NumericSummaryDTO(n, round(stats.getMean()), round(stats.getPercentile(50)),
                stdDev, round(stats.getMin()), round(stats.getMax()), skewness, kurtosis, outlierCount);
    }

    // --- Relaciones entre variables (Fase 5): correlación de Pearson + regresión bivariada ---
    //
    // A diferencia de /stats/comparisons, esto NO depende del designType: la relación entre dos
    // variables continuas medidas sobre las mismas personas tiene sentido en cualquier diseño (es
    // la pregunta central en CROSS_SECTIONAL, y un complemento útil en el resto). No se estratifica
    // por grupo ni por fase todavía: se calcula sobre toda la muestra combinada, una simplificación
    // de alcance documentada para una fase posterior. Mediación/moderación quedan deliberadamente
    // fuera: exigen bootstrapping y contrastes de efectos indirectos que no se pueden implementar
    // con garantías sin poder compilar en este entorno.
    public ExperimentRelationshipsDTO getExperimentRelationships(Long experimentId, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to view stats for this experiment");
        }

        List<Response> allResponses = responseRepository.findByExperimentId(experimentId);
        Map<Long, List<Response>> responsesByQuestionId = allResponses.stream()
                .collect(Collectors.groupingBy(r -> r.getQuestion().getId()));

        List<Phase> phases = phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(experimentId);
        List<Question> numericQuestions = new ArrayList<>();
        for (Phase phase : phases) {
            questionRepository.findByPhaseIdOrderByQuestionOrderAsc(phase.getId()).stream()
                    .filter(q -> q.getType() == QuestionType.NUMBER || q.getType() == QuestionType.SCALE)
                    .forEach(numericQuestions::add);
        }

        if (numericQuestions.size() < 2) {
            return ExperimentRelationshipsDTO.notApplicable(
                    "Este experimento tiene menos de dos preguntas numéricas/escala: no hay pares de variables que correlacionar.");
        }

        List<RelationshipResultDTO> relationships = new ArrayList<>();
        for (int i = 0; i < numericQuestions.size(); i++) {
            for (int j = i + 1; j < numericQuestions.size(); j++) {
                Question qa = numericQuestions.get(i);
                Question qb = numericQuestions.get(j);

                Map<Long, Integer> valoresA = valuesByEnrollment(responsesByQuestionId.getOrDefault(qa.getId(), List.of()));
                Map<Long, Integer> valoresB = valuesByEnrollment(responsesByQuestionId.getOrDefault(qb.getId(), List.of()));

                List<Double> xs = new ArrayList<>();
                List<Double> ys = new ArrayList<>();
                for (Map.Entry<Long, Integer> entry : valoresA.entrySet()) {
                    Integer valorB = valoresB.get(entry.getKey());
                    if (valorB != null) {
                        xs.add(entry.getValue().doubleValue());
                        ys.add(valorB.doubleValue());
                    }
                }

                // Con menos de 4 pares no hay datos suficientes para un coeficiente de correlación
                // mínimamente estable: se omite el par (igual que el resto de gates n>=4 del
                // servicio), no se informa un resultado engañoso en vez de "no hay dato todavía".
                if (xs.size() < 4) continue;

                relationships.add(correlationAndRegression(qa.getText(), qb.getText(), xs, ys));
            }
        }

        if (relationships.isEmpty()) {
            return ExperimentRelationshipsDTO.notApplicable(
                    "Todavía no hay suficientes participantes con respuesta en al menos dos preguntas "
                            + "numéricas/escala (se necesitan al menos 4 por par).");
        }
        return new ExperimentRelationshipsDTO(true, null, relationships);
    }

    // Correlación de Pearson (reutilizando el mismo cálculo manual que en fiabilidad) + su
    // significación (t de Student, df=n-2) + regresión lineal simple derivada analíticamente de r
    // y las medias/desviaciones típicas de cada variable (b1 = r·sdY/sdX; b0 = meanY − b1·meanX;
    // R² = r²): es la forma cerrada equivalente a resolver mínimos cuadrados para el caso
    // bivariado, así que no hace falta una segunda implementación de regresión aparte.
    private RelationshipResultDTO correlationAndRegression(String textA, String textB,
                                                            List<Double> xs, List<Double> ys) {
        int n = xs.size();
        double[] x = new double[n];
        double[] y = new double[n];
        for (int i = 0; i < n; i++) {
            x[i] = xs.get(i);
            y[i] = ys.get(i);
        }

        double r = pearson(x, y);

        DescriptiveStatistics statsX = new DescriptiveStatistics();
        for (double v : x) statsX.addValue(v);
        DescriptiveStatistics statsY = new DescriptiveStatistics();
        for (double v : y) statsY.addValue(v);

        double sdX = statsX.getStandardDeviation();
        double sdY = statsY.getStandardDeviation();

        Double pValue = null;
        if (n > 2 && Math.abs(r) < 1.0) {
            double df = n - 2.0;
            double t = r * Math.sqrt(df) / Math.sqrt(1 - r * r);
            TDistribution tDist = new TDistribution(df);
            pValue = round2(2 * (1 - tDist.cumulativeProbability(Math.abs(t))));
        }

        Double slope = null;
        Double intercept = null;
        if (sdX > 0) {
            slope = round2(r * (sdY / sdX));
            intercept = round2(statsY.getMean() - slope * statsX.getMean());
        }

        return new RelationshipResultDTO(textA, textB, n, round2(r), pValue, slope, intercept, round2(r * r));
    }

    // --- Texto y datos cualitativos (Fase 6): frecuencia de palabras + longitud de respuesta ---
    //
    // No es un análisis lingüístico (no hay lematización, ni detección de tema/sentimiento, ni
    // agrupación semántica): es un conteo de frecuencia tras quitar stopwords y palabras muy
    // cortas, pensado como primer vistazo rápido a respuestas de texto libre, no como sustituto de
    // un análisis cualitativo con codificación manual.
    public ExperimentQualitativeDTO getExperimentQualitative(Long experimentId, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to view stats for this experiment");
        }

        List<Response> allResponses = responseRepository.findByExperimentId(experimentId);
        Map<Long, List<Response>> responsesByQuestionId = allResponses.stream()
                .collect(Collectors.groupingBy(r -> r.getQuestion().getId()));

        List<Phase> phases = phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(experimentId);
        List<Question> textQuestions = new ArrayList<>();
        for (Phase phase : phases) {
            questionRepository.findByPhaseIdOrderByQuestionOrderAsc(phase.getId()).stream()
                    .filter(q -> q.getType() == QuestionType.TEXT)
                    .forEach(textQuestions::add);
        }

        if (textQuestions.isEmpty()) {
            return ExperimentQualitativeDTO.notApplicable(
                    "Este experimento no tiene preguntas de texto libre todavía.");
        }

        List<TextQuestionStatsDTO> results = textQuestions.stream()
                .map(q -> textQuestionStats(q, responsesByQuestionId.getOrDefault(q.getId(), List.of())))
                .toList();
        return new ExperimentQualitativeDTO(true, null, results);
    }

    private TextQuestionStatsDTO textQuestionStats(Question question, List<Response> responses) {
        List<String> textos = responses.stream()
                .map(Response::getTextValue)
                .filter(t -> t != null && !t.isBlank())
                .toList();

        if (textos.isEmpty()) {
            return new TextQuestionStatsDTO(question.getId(), question.getText(), 0, null, List.of());
        }

        Map<String, Long> frecuencias = new LinkedHashMap<>();
        long totalPalabras = 0;
        for (String texto : textos) {
            List<String> palabras = tokenize(texto);
            totalPalabras += palabras.size();
            for (String palabra : palabras) {
                frecuencias.merge(palabra, 1L, Long::sum);
            }
        }

        List<WordFrequencyDTO> topWords = frecuencias.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(10)
                .map(e -> new WordFrequencyDTO(e.getKey(), e.getValue()))
                .toList();

        double avgWordCount = totalPalabras / (double) textos.size();

        return new TextQuestionStatsDTO(question.getId(), question.getText(), textos.size(),
                round2(avgWordCount), topWords);
    }

    // Minúsculas, quita todo lo que no sea letra (acentos incluidos vía \p{L}) o espacio, colapsa
    // espacios y filtra stopwords + palabras de 2 letras o menos (demasiado cortas para aportar
    // señal temática: "de", "un", "no"...).
    private List<String> tokenize(String texto) {
        String limpio = texto.toLowerCase().replaceAll("[^\\p{L}\\s]", " ").trim();
        if (limpio.isEmpty()) return List.of();
        return Arrays.stream(limpio.split("\\s+"))
                .filter(w -> w.length() > 2 && !STOPWORDS_ES.contains(w))
                .toList();
    }

    // --- Longitudinal avanzado (Fase 7): serie temporal por fase + tendencia ---
    //
    // Solo aplica a designType==LONGITUDINAL. Empareja preguntas NUMBER/SCALE entre fases por
    // posición (questionOrder), igual que comparePaired en Fase 3: asume que el investigador
    // repite la misma medida en cada oleada con el mismo orden. La tendencia (trendSlope/
    // trendPValue) es una regresión OLS de valor~orden de fase sobre TODAS las observaciones
    // individuales agrupadas, no un modelo de curva de crecimiento por sujeto (multinivel/mixto):
    // una simplificación de alcance documentada, igual que en fases anteriores.
    public ExperimentLongitudinalDTO getExperimentLongitudinal(Long experimentId, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to view stats for this experiment");
        }

        if (experiment.getDesignType() != DesignType.LONGITUDINAL) {
            return ExperimentLongitudinalDTO.notApplicable(
                    "Este análisis solo aplica a experimentos con diseño LONGITUDINAL.");
        }

        List<Phase> phases = phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(experimentId);
        if (phases.size() < 2) {
            return ExperimentLongitudinalDTO.notApplicable(
                    "Este experimento longitudinal todavía no tiene al menos 2 fases (oleadas).");
        }

        List<Response> allResponses = responseRepository.findByExperimentId(experimentId);
        Map<Long, List<Response>> responsesByQuestionId = allResponses.stream()
                .collect(Collectors.groupingBy(r -> r.getQuestion().getId()));

        List<List<Question>> preguntasPorFase = new ArrayList<>();
        for (Phase phase : phases) {
            preguntasPorFase.add(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(phase.getId()).stream()
                    .filter(q -> q.getType() == QuestionType.NUMBER || q.getType() == QuestionType.SCALE)
                    .toList());
        }

        int pares = preguntasPorFase.stream().mapToInt(List::size).min().orElse(0);
        if (pares == 0) {
            return ExperimentLongitudinalDTO.notApplicable(
                    "No todas las fases tienen una pregunta numérica/escala en la misma posición para seguir en el tiempo.");
        }

        List<LongitudinalQuestionDTO> resultados = new ArrayList<>();
        for (int k = 0; k < pares; k++) {
            List<LongitudinalTimePointDTO> timepoints = new ArrayList<>();
            List<Double> xs = new ArrayList<>();
            List<Double> ys = new ArrayList<>();

            for (int f = 0; f < phases.size(); f++) {
                Phase phase = phases.get(f);
                Question question = preguntasPorFase.get(f).get(k);
                List<Response> responses = responsesByQuestionId.getOrDefault(question.getId(), List.of());
                List<Integer> valores = responses.stream().map(Response::getNumericValue)
                        .filter(v -> v != null).toList();

                timepoints.add(new LongitudinalTimePointDTO(phase.getId(), phase.getName(),
                        phase.getPhaseOrder(), numericSummary(valores)));

                for (Integer valor : valores) {
                    xs.add((double) phase.getPhaseOrder());
                    ys.add(valor.doubleValue());
                }
            }

            Double trendSlope = null;
            Double trendPValue = null;
            if (xs.size() >= 4) {
                RelationshipResultDTO trend = correlationAndRegression("Orden de fase", "Valor", xs, ys);
                trendSlope = trend.slope();
                trendPValue = trend.pValue();
            }

            String questionText = preguntasPorFase.get(0).get(k).getText();
            resultados.add(new LongitudinalQuestionDTO(preguntasPorFase.get(0).get(k).getId(), questionText,
                    timepoints, trendSlope, trendPValue));
        }

        return new ExperimentLongitudinalDTO(true, null, resultados);
    }

    // --- Transparencia y potencia estadística (Fase 8) ---
    //
    // Reutiliza getExperimentComparisons (misma fuente de verdad, no se recalculan los tests) y
    // añade, para cada comparación, el tamaño de muestra recomendado según la aproximación de
    // Cohen (1988) para alfa=.05/potencia=.80, comparado con el tamaño actual. No es un cálculo
    // exacto de potencia post-hoc con distribuciones no centrales (t/F no central): esa precisión
    // exigiría clases de Apache Commons Math que no se pueden verificar sin poder compilar aquí.
    public ExperimentPowerDTO getExperimentPower(Long experimentId, String supabaseId) {
        ExperimentComparisonsDTO comparisons = getExperimentComparisons(experimentId, supabaseId);
        if (!comparisons.applicable()) {
            return ExperimentPowerDTO.notApplicable(
                    "No hay comparaciones calculadas todavía para este experimento: " + comparisons.reason());
        }

        List<PowerAnalysisItemDTO> items = new ArrayList<>();
        for (ComparisonResultDTO c : comparisons.comparisons()) {
            PowerAnalysisItemDTO item = powerForComparison(c);
            if (item != null) items.add(item);
        }

        if (items.isEmpty()) {
            return ExperimentPowerDTO.notApplicable(
                    "Ninguna de las comparaciones calculadas tiene un tamaño de efecto disponible para estimar potencia.");
        }
        return new ExperimentPowerDTO(true, null, items);
    }

    private PowerAnalysisItemDTO powerForComparison(ComparisonResultDTO c) {
        if (c.effectSize() == null) return null;
        double effect = Math.abs(c.effectSize());
        if (effect == 0) return null;

        return switch (c.comparisonType()) {
            case "INDEPENDENT_T_TEST" -> {
                long totalN = Math.round(c.df1() + 2);
                long currentNPerGroup = Math.round(totalN / 2.0);
                double recommended = 2 * Math.pow((Z_ALPHA2 + Z_BETA) / effect, 2);
                yield new PowerAnalysisItemDTO(c.questionText(), c.comparisonType(), c.effectSize(),
                        c.effectSizeType(), currentNPerGroup, round2(recommended), currentNPerGroup < recommended);
            }
            case "PAIRED_T_TEST" -> {
                long currentN = Math.round(c.df1() + 1);
                double recommended = Math.pow((Z_ALPHA2 + Z_BETA) / effect, 2);
                yield new PowerAnalysisItemDTO(c.questionText(), c.comparisonType(), c.effectSize(),
                        c.effectSizeType(), currentN, round2(recommended), currentN < recommended);
            }
            case "ONE_WAY_ANOVA" -> {
                long groupsCount = Math.round(c.df1() + 1);
                long totalN = Math.round(c.df2() + groupsCount);
                long currentNPerGroup = Math.round(totalN / (double) groupsCount);
                // eta² -> f de Cohen: f = sqrt(eta² / (1 - eta²)). Si eta²>=1 (numéricamente, por
                // redondeo) no hay f finito: se omite esta comparación en vez de dividir por 0.
                if (effect >= 1.0) yield null;
                double f = Math.sqrt(effect / (1 - effect));
                if (f == 0) yield null;
                double recommended = Math.pow((Z_ALPHA2 + Z_BETA) / f, 2);
                yield new PowerAnalysisItemDTO(c.questionText(), c.comparisonType(), c.effectSize(),
                        c.effectSizeType(), currentNPerGroup, round2(recommended), currentNPerGroup < recommended);
            }
            default -> null;
        };
    }

    // --- Reporte APA y exportación (Fase 9) ---
    //
    // Da formato en estilo APA a resultados YA calculados por el resto de endpoints de /stats (no
    // recalcula nada aquí): pensado para pegar en el apartado de Resultados de un artículo o TFG.
    // Los p-valores conservan solo 2 decimales, la precisión con la que ya se calculan en el resto
    // del panel — no los 3 decimales habituales en APA, esa precisión ya se perdió al redondear.
    public ExperimentReportDTO getExperimentReport(Long experimentId, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to view stats for this experiment");
        }

        ExperimentOverviewStatsDTO overview = getExperimentOverviewStats(experimentId, supabaseId);
        ExperimentComparisonsDTO comparisons = getExperimentComparisons(experimentId, supabaseId);
        ExperimentReliabilityDTO reliability = getExperimentReliability(experimentId, supabaseId);
        ExperimentRelationshipsDTO relationships = getExperimentRelationships(experimentId, supabaseId);
        ExperimentPowerDTO power = getExperimentPower(experimentId, supabaseId);

        List<ReportSectionDTO> sections = List.of(
                descriptivesSection(overview),
                comparisonsSection(comparisons),
                reliabilitySection(reliability),
                relationshipsSection(relationships),
                powerSection(power));

        String generatedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        return new ExperimentReportDTO(experiment.getTitle(), generatedAt, sections);
    }

    private ReportSectionDTO descriptivesSection(ExperimentOverviewStatsDTO overview) {
        List<String> lines = new ArrayList<>();
        for (QuestionOverviewStatsDTO q : overview.questions()) {
            if (q.overallNumeric() != null && q.overallNumeric().n() > 0) {
                NumericSummaryDTO s = q.overallNumeric();
                lines.add(q.questionText() + ": M = " + s.mean() + ", DE = "
                        + (s.stdDev() != null ? s.stdDev() : "n/d") + " (n = " + s.n() + ")");
            } else if (q.overallFrequencies() != null && !q.overallFrequencies().isEmpty()) {
                String frecuencias = q.overallFrequencies().entrySet().stream()
                        .map(e -> e.getKey() + " = " + e.getValue())
                        .collect(Collectors.joining(", "));
                lines.add(q.questionText() + ": " + frecuencias);
            }
        }
        if (overview.attentionChecks() != null && overview.attentionChecks().totalAttentionCheckQuestions() > 0) {
            lines.add("Calidad de atención: " + overview.attentionChecks().overallPassRate()
                    + "% de respuestas correctas en preguntas de control (n = "
                    + overview.attentionChecks().totalResponses() + ")");
        }
        if (lines.isEmpty()) lines.add("Todavía no hay respuestas suficientes para describir.");
        return new ReportSectionDTO("Descriptivos", lines);
    }

    private ReportSectionDTO comparisonsSection(ExperimentComparisonsDTO comparisons) {
        if (!comparisons.applicable()) {
            return new ReportSectionDTO("Comparaciones", List.of(comparisons.reason()));
        }
        List<String> lines = comparisons.comparisons().stream().map(c -> {
            String tStat = c.testStatistic() != null ? String.valueOf(c.testStatistic()) : "n/d";
            String stat = "ONE_WAY_ANOVA".equals(c.comparisonType())
                    ? "F(" + fmtDf(c.df1()) + ", " + fmtDf(c.df2()) + ") = " + tStat
                    : "t(" + fmtDf(c.df1()) + ") = " + tStat;
            String effect = c.effectSize() != null
                    ? ", " + ("COHEN_D".equals(c.effectSizeType()) ? "d" : "ηp²") + " = " + c.effectSize()
                    : "";
            return c.questionText() + ": " + stat + ", " + apaP(c.pValue()) + effect;
        }).toList();
        return new ReportSectionDTO("Comparaciones", lines);
    }

    private ReportSectionDTO reliabilitySection(ExperimentReliabilityDTO reliability) {
        if (!reliability.applicable()) {
            return new ReportSectionDTO("Fiabilidad", List.of(reliability.reason()));
        }
        List<String> lines = reliability.scales().stream()
                .map(s -> s.scaleName() + ": α = " + (s.cronbachAlpha() != null ? s.cronbachAlpha() : "n/d")
                        + " (n = " + s.n() + ", " + s.itemCount() + " ítems)")
                .toList();
        return new ReportSectionDTO("Fiabilidad", lines);
    }

    private ReportSectionDTO relationshipsSection(ExperimentRelationshipsDTO relationships) {
        if (!relationships.applicable()) {
            return new ReportSectionDTO("Relaciones entre variables", List.of(relationships.reason()));
        }
        List<String> lines = relationships.relationships().stream()
                .map(r -> r.variableAText() + " - " + r.variableBText() + ": r(" + (r.n() - 2) + ") = " + r.r()
                        + ", " + apaP(r.pValue()))
                .toList();
        return new ReportSectionDTO("Relaciones entre variables", lines);
    }

    private ReportSectionDTO powerSection(ExperimentPowerDTO power) {
        if (!power.applicable()) {
            return new ReportSectionDTO("Potencia estadística", List.of(power.reason()));
        }
        List<String> lines = power.items().stream()
                .map(i -> i.questionText() + ": n actual = " + i.currentN() + ", recomendado ≈ "
                        + (int) Math.ceil(i.recommendedN()) + " ("
                        + (i.underpowered() ? "subpotenciado" : "suficiente") + ")")
                .toList();
        return new ReportSectionDTO("Potencia estadística", lines);
    }

    private String fmtDf(Double df) {
        if (df == null) return "n/d";
        if (df == Math.floor(df)) return String.valueOf(df.intValue());
        return String.valueOf(df);
    }

    private String apaP(Double p) {
        if (p == null) return "p n/d";
        if (p < 0.001) return "p < .001";
        String formatted = String.format("%.2f", p);
        if (formatted.startsWith("0.")) formatted = formatted.substring(1);
        return "p = " + formatted;
    }
}
