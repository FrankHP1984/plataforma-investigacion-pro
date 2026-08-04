package com.research.experimentplatform.validation.designtype;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.PhaseRepository;
import com.research.experimentplatform.repository.QuestionRepository;
import com.research.experimentplatform.repository.ResponseRepository;
import com.research.experimentplatform.validation.ValidationMessages;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class WithinSubjectsRules implements DesignTypeRules {

    private final PhaseRepository phaseRepository;
    private final QuestionRepository questionRepository;
    private final ResponseRepository responseRepository;
    private final EnrollmentRepository enrollmentRepository;

    public WithinSubjectsRules(PhaseRepository phaseRepository, QuestionRepository questionRepository,
                                ResponseRepository responseRepository, EnrollmentRepository enrollmentRepository) {
        this.phaseRepository = phaseRepository;
        this.questionRepository = questionRepository;
        this.responseRepository = responseRepository;
        this.enrollmentRepository = enrollmentRepository;
    }

    @Override
    public DesignType type() {
        return DesignType.WITHIN_SUBJECTS;
    }

    @Override
    public void validateStructureForActivation(Experiment experiment, List<Phase> phases, List<Group> groups) {
        if (phases.size() < 2) {
            throw new BadRequestException(ValidationMessages.cantidadFasesWithinSubjects(phases.size()));
        }
    }

    // Bloqueamos cada condición hasta que la anterior, según la secuencia contrabalanceada del
    // participante, esté completamente respondida.
    @Override
    public void validateSequence(Enrollment enrollment, Phase phase, Long enrollmentId) {
        String secuencia = enrollment.getPhaseSequence();
        if (secuencia == null || secuencia.isBlank()) return;

        String[] partes = secuencia.split(",");

        int posicionActual = -1;
        for (int i = 0; i < partes.length; i++) {
            if (partes[i].trim().equals(String.valueOf(phase.getId()))) {
                posicionActual = i;
                break;
            }
        }

        if (posicionActual > 0) {
            Long idFaseAnterior = Long.parseLong(partes[posicionActual - 1].trim());
            long totalPreguntas = questionRepository.countByPhaseId(idFaseAnterior);
            long respuestasDadas = responseRepository
                    .findByEnrollmentIdAndPhaseId(enrollmentId, idFaseAnterior)
                    .size();

            if (respuestasDadas < totalPreguntas) {
                Phase faseAnterior = phaseRepository.findById(idFaseAnterior).orElse(null);
                String nombreAnterior = faseAnterior != null ? faseAnterior.getName() : "la condición anterior";
                throw new BadRequestException(ValidationMessages.condicionAnteriorIncompleta(nombreAnterior));
            }
        }
    }

    // Asigna una secuencia de fases rotada (contrabalanceo) al inscribirse.
    @Override
    public void onParticipantEnrolled(Enrollment enrollment) {
        if (enrollment.getPhaseSequence() != null && !enrollment.getPhaseSequence().isBlank()) {
            return;
        }
        Experiment experiment = enrollment.getExperiment();
        List<Phase> fases = phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(experiment.getId());
        if (fases.isEmpty()) return;

        int numInscritos = enrollmentRepository.findByExperimentId(experiment.getId()).size();
        int total = fases.size();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < total; i++) {
            int indice = (i + numInscritos) % total;
            if (i > 0) {
                sb.append(",");
            }
            sb.append(fases.get(indice).getId());
        }
        enrollment.setPhaseSequence(sb.toString());
    }
}
