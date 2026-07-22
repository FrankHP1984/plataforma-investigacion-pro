package com.research.experimentplatform.validation.designtype;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.repository.PhaseRepository;
import com.research.experimentplatform.repository.QuestionRepository;
import com.research.experimentplatform.repository.ResponseRepository;
import com.research.experimentplatform.validation.ValidationMessages;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PretestPosttestRules implements DesignTypeRules {

    private final PhaseRepository phaseRepository;
    private final QuestionRepository questionRepository;
    private final ResponseRepository responseRepository;

    public PretestPosttestRules(PhaseRepository phaseRepository, QuestionRepository questionRepository,
                                 ResponseRepository responseRepository) {
        this.phaseRepository = phaseRepository;
        this.questionRepository = questionRepository;
        this.responseRepository = responseRepository;
    }

    @Override
    public DesignType type() {
        return DesignType.PRETEST_POSTTEST;
    }

    @Override
    public void validateStructureForActivation(Experiment experiment, List<Phase> phases, List<Group> groups) {
        if (phases.size() != 2) {
            throw new BadRequestException(ValidationMessages.cantidadFasesPretestPosttest(phases.size()));
        }
    }

    @Override
    public boolean usesSingleTimeline() {
        return true;
    }

    @Override
    public boolean requiresPhaseEndDate() {
        return true;
    }

    // Bloqueamos una fase hasta que la anterior esté completamente respondida.
    @Override
    public void validateSequence(Enrollment enrollment, Phase phase, Long enrollmentId) {
        List<Phase> fases = phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(enrollment.getExperiment().getId());

        int indiceFaseActual = -1;
        for (int i = 0; i < fases.size(); i++) {
            if (fases.get(i).getId().equals(phase.getId())) {
                indiceFaseActual = i;
                break;
            }
        }

        if (indiceFaseActual > 0) {
            Phase faseAnterior = fases.get(indiceFaseActual - 1);
            long totalPreguntas = questionRepository.countByPhaseId(faseAnterior.getId());
            long respuestasDadas = responseRepository
                    .findByEnrollmentIdAndPhaseId(enrollmentId, faseAnterior.getId())
                    .size();

            if (respuestasDadas < totalPreguntas) {
                throw new BadRequestException(ValidationMessages.faseAnteriorIncompleta(faseAnterior.getName()));
            }
        }
    }
}
