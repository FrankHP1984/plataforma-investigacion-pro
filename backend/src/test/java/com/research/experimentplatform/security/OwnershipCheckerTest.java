package com.research.experimentplatform.security;

import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OwnershipCheckerTest {

    @Mock
    private ExperimentRepository experimentRepository;

    @Mock
    private EnrollmentRepository enrollmentRepository;

    @InjectMocks
    private OwnershipChecker ownershipChecker;

    private User dueno;
    private Experiment experimento;

    @BeforeEach
    void setUp() {
        dueno = new User("supa-dueno", "dueno@test.com", UserRole.RESEARCHER);
        dueno.setId(1L);
        experimento = new Experiment("Test", null, DesignType.LONGITUDINAL,
                ExperimentStatus.DRAFT, dueno);
        experimento.setId(10L);
    }

    // --- canModify ---

    @Test
    void canModify_mismoSupabaseId_devuelveTrue() {
        assertTrue(ownershipChecker.canModify(experimento, "supa-dueno"));
    }

    @Test
    void canModify_supabaseIdDistinto_devuelveFalse() {
        assertFalse(ownershipChecker.canModify(experimento, "supa-otro"));
    }

    // --- checkExperimentOwnership ---

    @Test
    void checkExperimentOwnership_esElDueno_noLanza() {
        when(experimentRepository.findById(10L)).thenReturn(Optional.of(experimento));

        assertDoesNotThrow(() -> ownershipChecker.checkExperimentOwnership(10L, "supa-dueno"));
    }

    @Test
    void checkExperimentOwnership_noEsElDueno_lanzaForbidden() {
        when(experimentRepository.findById(10L)).thenReturn(Optional.of(experimento));

        assertThrows(ForbiddenException.class,
                () -> ownershipChecker.checkExperimentOwnership(10L, "supa-otro"));
    }

    @Test
    void checkExperimentOwnership_experimentoNoExiste_lanzaResourceNotFound() {
        when(experimentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> ownershipChecker.checkExperimentOwnership(99L, "supa-dueno"));
    }

    // --- checkParticipantOwnership ---

    @Test
    void checkParticipantOwnership_tieneEnrollmentEnExperimentoDelInvestigador_noLanza() {
        when(enrollmentRepository.existsByParticipantIdAndExperimentOwnerSupabaseId(7L, "supa-dueno"))
                .thenReturn(true);

        assertDoesNotThrow(() -> ownershipChecker.checkParticipantOwnership(7L, "supa-dueno"));
    }

    @Test
    void checkParticipantOwnership_sinRelacionConElInvestigador_lanzaForbidden() {
        when(enrollmentRepository.existsByParticipantIdAndExperimentOwnerSupabaseId(7L, "supa-otro"))
                .thenReturn(false);

        assertThrows(ForbiddenException.class,
                () -> ownershipChecker.checkParticipantOwnership(7L, "supa-otro"));
    }
}
