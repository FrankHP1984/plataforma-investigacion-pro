package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.CreateMeasurementScaleRequest;
import com.research.experimentplatform.dto.MeasurementScaleDTO;
import com.research.experimentplatform.dto.ScaleItemDTO;
import com.research.experimentplatform.dto.ScaleItemRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.MeasurementScale;
import com.research.experimentplatform.model.Question;
import com.research.experimentplatform.model.QuestionType;
import com.research.experimentplatform.model.ScaleItem;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.MeasurementScaleRepository;
import com.research.experimentplatform.repository.QuestionRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import com.research.experimentplatform.validation.ExperimentValidator;
import com.research.experimentplatform.validation.ValidationMessages;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

// CRUD de MeasurementScale/ScaleItem (Fase 4: escalas y fiabilidad). Mirroring GroupService:
// una escala es parte de la "estructura" del experimento (como grupos/fases/preguntas), así
// que solo puede crearse/borrarse mientras el experimento está en DRAFT — igual que decidir qué
// preguntas forman una escala psicométrica debería fijarse antes de recoger datos.
@Service
public class MeasurementScaleService {

    private final MeasurementScaleRepository measurementScaleRepository;
    private final ExperimentRepository experimentRepository;
    private final QuestionRepository questionRepository;
    private final OwnershipChecker ownershipChecker;
    private final ExperimentValidator experimentValidator;

    public MeasurementScaleService(MeasurementScaleRepository measurementScaleRepository,
                                    ExperimentRepository experimentRepository,
                                    QuestionRepository questionRepository,
                                    OwnershipChecker ownershipChecker,
                                    ExperimentValidator experimentValidator) {
        this.measurementScaleRepository = measurementScaleRepository;
        this.experimentRepository = experimentRepository;
        this.questionRepository = questionRepository;
        this.ownershipChecker = ownershipChecker;
        this.experimentValidator = experimentValidator;
    }

    @Transactional
    public MeasurementScaleDTO createScale(Long experimentId, CreateMeasurementScaleRequest request, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.EXPERIMENTO_NO_ENCONTRADO));

        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to modify this experiment");
        }
        experimentValidator.validateStructureEditable(experiment);

        List<ScaleItemRequest> itemRequests = request.getItems();
        if (itemRequests == null || itemRequests.size() < 2) {
            throw new BadRequestException(ValidationMessages.ESCALA_MINIMO_2_ITEMS);
        }

        Set<Long> seenQuestionIds = new HashSet<>();
        MeasurementScale scale = new MeasurementScale(request.getName(), experiment);

        int order = 1;
        for (ScaleItemRequest itemRequest : itemRequests) {
            Long questionId = itemRequest.getQuestionId();
            if (!seenQuestionIds.add(questionId)) {
                throw new BadRequestException(ValidationMessages.ESCALA_ITEMS_DUPLICADOS);
            }

            Question question = questionRepository.findById(questionId)
                    .orElseThrow(() -> new BadRequestException(ValidationMessages.itemPreguntaNoEncontrada(questionId)));

            if (question.getPhase() == null || question.getPhase().getExperiment() == null
                    || !question.getPhase().getExperiment().getId().equals(experimentId)) {
                throw new BadRequestException(ValidationMessages.itemPreguntaNoEncontrada(questionId));
            }
            if (question.getType() != QuestionType.SCALE) {
                throw new BadRequestException(ValidationMessages.itemDebeSerTipoScale(questionId));
            }

            scale.getItems().add(new ScaleItem(scale, question, itemRequest.isReversed(), order));
            order++;
        }

        MeasurementScale saved = measurementScaleRepository.save(scale);
        return convertToDTO(saved);
    }

    public List<MeasurementScaleDTO> getScalesByExperiment(Long experimentId) {
        return measurementScaleRepository.findByExperimentId(experimentId).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public void deleteScale(Long scaleId, String supabaseId) {
        MeasurementScale scale = measurementScaleRepository.findById(scaleId)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.ESCALA_NO_ENCONTRADA));
        if (!ownershipChecker.canModify(scale.getExperiment(), supabaseId)) {
            throw new ForbiddenException("You do not have permission to modify this experiment");
        }
        experimentValidator.validateStructureEditable(scale.getExperiment());
        measurementScaleRepository.delete(scale);
    }

    public MeasurementScaleDTO convertToDTO(MeasurementScale scale) {
        List<ScaleItemDTO> items = new ArrayList<>(scale.getItems()).stream()
                .sorted(Comparator.comparing(ScaleItem::getItemOrder))
                .map(item -> new ScaleItemDTO(
                        item.getQuestion().getId(),
                        item.getQuestion().getText(),
                        item.isReversed(),
                        item.getItemOrder()))
                .collect(Collectors.toList());

        return new MeasurementScaleDTO(
                scale.getId(),
                scale.getName(),
                scale.getExperiment().getId(),
                items);
    }
}
