package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.ExperimentIdentificationDTO;
import com.research.experimentplatform.dto.ExperimentIdentificationRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExperimentIdentificationServiceTest {

    @Mock ExperimentRepository experimentRepository;
    @Mock OwnershipChecker ownershipChecker;

    @Test
    void updateDraftStoresStructuredIdentification() {
        Experiment experiment = new Experiment();
        experiment.setId(7L);
        experiment.setStatus(ExperimentStatus.DRAFT);
        when(experimentRepository.findById(7L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "researcher")).thenReturn(true);
        when(experimentRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ExperimentIdentificationService service =
                new ExperimentIdentificationService(experimentRepository, ownershipChecker);
        ExperimentIdentificationDTO result = service.update(7L,
                new ExperimentIdentificationRequest("PROTO-7", "MEM", "Memoria para participantes",
                        "Ensayo aleatorizado sobre memoria", "Resumen estructurado del estudio"),
                "researcher");

        assertEquals("EPI-7", result.internalIdentifier());
        assertEquals("PROTO-7", result.protocolIdentifier());
        assertTrue(result.structurallyComplete());
        assertTrue(result.missingFields().isEmpty());
    }

    @Test
    void updateActiveRequiresFutureProtocolAmendment() {
        Experiment experiment = new Experiment();
        experiment.setId(7L);
        experiment.setStatus(ExperimentStatus.ACTIVE);
        when(experimentRepository.findById(7L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "researcher")).thenReturn(true);

        ExperimentIdentificationService service =
                new ExperimentIdentificationService(experimentRepository, ownershipChecker);

        assertThrows(BadRequestException.class, () -> service.update(7L,
                new ExperimentIdentificationRequest(null, null, "Público", "Científico", "Resumen"),
                "researcher"));
    }
}
