package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.SubmitResponseRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.EnrollmentStatus;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Participant;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.model.Question;
import com.research.experimentplatform.model.QuestionType;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.PhaseRepository;
import com.research.experimentplatform.repository.QuestionRepository;
import com.research.experimentplatform.repository.ResponseRepository;
import com.research.experimentplatform.validation.ResponseValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResponseServiceDependencyTest {

    @Mock ResponseRepository responseRepository;
    @Mock EnrollmentRepository enrollmentRepository;
    @Mock QuestionRepository questionRepository;
    @Mock PhaseRepository phaseRepository;
    @Mock ResponseValidator responseValidator;

    private ResponseService service;

    @BeforeEach
    void setUp() {
        service = new ResponseService(responseRepository, enrollmentRepository, questionRepository,
                phaseRepository, responseValidator);
    }

    @Test
    void submitResponse_bloqueaSiUnaDependenciaNoEstaCompleta() {
        Experiment experiment = new Experiment();
        experiment.setId(1L);
        Phase baseline = new Phase("Baseline", 1, experiment);
        baseline.setId(10L);
        Phase followUp = new Phase("Follow-up", 2, experiment);
        followUp.setId(20L);
        followUp.setPrerequisites(new LinkedHashSet<>(List.of(baseline)));
        Question question = new Question("Resultado", QuestionType.NUMBER, followUp, 1);
        question.setId(30L);
        Enrollment enrollment = new Enrollment(new Participant(), experiment, EnrollmentStatus.ACTIVE);
        enrollment.setId(40L);
        SubmitResponseRequest request = new SubmitResponseRequest();
        request.setQuestionId(30L);
        request.setNumericValue(4);

        when(enrollmentRepository.findById(40L)).thenReturn(Optional.of(enrollment));
        when(questionRepository.findById(30L)).thenReturn(Optional.of(question));
        when(questionRepository.countByPhaseId(10L)).thenReturn(2L);
        when(responseRepository.findByEnrollmentIdAndPhaseId(40L, 10L)).thenReturn(List.of());

        assertThrows(BadRequestException.class, () -> service.submitResponse(40L, request));
        verify(responseRepository, never()).save(any());
    }
}
