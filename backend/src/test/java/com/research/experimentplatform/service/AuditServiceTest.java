package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.AuditEventDTO;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentAuditAction;
import com.research.experimentplatform.model.ExperimentAuditEvent;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.ExperimentAuditEventRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Fase E: historial de cambios. Lo que se fija aqui es sobre todo la regla de que auditar nunca
// puede impedir la accion auditada.
@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    private ExperimentAuditEventRepository auditRepository;
    @Mock
    private ExperimentRepository experimentRepository;
    @Mock
    private OwnershipChecker ownershipChecker;

    @InjectMocks
    private AuditService auditService;

    private User actor;
    private Experiment experimento;

    @BeforeEach
    void setUp() {
        actor = new User("supa-pi", "ana@ucm.es", UserRole.RESEARCHER);
        actor.setId(1L);
        experimento = new Experiment("Estudio", null, DesignType.LONGITUDINAL,
                ExperimentStatus.DRAFT, actor);
        experimento.setId(10L);
    }

    @Test
    void record_guardaElEventoConSuActorYDetalle() {
        auditService.record(experimento, actor, ExperimentAuditAction.COLLABORATOR_INVITED,
                "nuevo@example.test", "Rol ofrecido: COLLABORATOR");

        ArgumentCaptor<ExperimentAuditEvent> captor = ArgumentCaptor.forClass(ExperimentAuditEvent.class);
        verify(auditRepository).save(captor.capture());
        ExperimentAuditEvent evento = captor.getValue();
        assertEquals(ExperimentAuditAction.COLLABORATOR_INVITED, evento.getAction());
        assertEquals("nuevo@example.test", evento.getTargetLabel());
        // El correo del actor se copia como texto para que el historial sobreviva al borrado
        // de la cuenta.
        assertEquals("ana@ucm.es", evento.getActorEmail());
    }

    // La regla central de la Fase E: si el historial falla, la operacion auditada continua.
    @Test
    void record_siFallaElRepositorio_noPropagaLaExcepcion() {
        when(auditRepository.save(any(ExperimentAuditEvent.class)))
                .thenThrow(new RuntimeException("base de datos caida"));

        assertDoesNotThrow(() -> auditService.record(experimento, actor,
                ExperimentAuditAction.COLLABORATOR_REMOVED, "alguien@example.test", null));
    }

    @Test
    void record_sinActorConocido_guardaElEventoIgualmente() {
        auditService.record(experimento, null, ExperimentAuditAction.COLLABORATOR_LEFT,
                "alguien@example.test", null);

        ArgumentCaptor<ExperimentAuditEvent> captor = ArgumentCaptor.forClass(ExperimentAuditEvent.class);
        verify(auditRepository).save(captor.capture());
        assertNull(captor.getValue().getActorEmail());
    }

    @Test
    void listForExperiment_miembroDelEquipo_veElHistorial() {
        ExperimentAuditEvent evento = new ExperimentAuditEvent(experimento, actor,
                ExperimentAuditAction.PRINCIPAL_INVESTIGATOR_TRANSFERRED, "otro@example.test", "detalle");
        evento.setId(3L);
        evento.setCreatedAt(LocalDateTime.now());

        when(experimentRepository.findById(10L)).thenReturn(Optional.of(experimento));
        when(ownershipChecker.canView(experimento, "supa-visor")).thenReturn(true);
        when(auditRepository.findByExperimentIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(evento));

        List<AuditEventDTO> historial = auditService.listForExperiment(10L, "supa-visor");

        assertEquals(1, historial.size());
        assertEquals(ExperimentAuditAction.PRINCIPAL_INVESTIGATOR_TRANSFERRED, historial.get(0).action());
    }

    @Test
    void listForExperiment_sinPermisoDeLectura_lanzaForbidden() {
        when(experimentRepository.findById(10L)).thenReturn(Optional.of(experimento));
        when(ownershipChecker.canView(experimento, "supa-ajeno")).thenReturn(false);

        assertThrows(ForbiddenException.class, () -> auditService.listForExperiment(10L, "supa-ajeno"));
    }
}
