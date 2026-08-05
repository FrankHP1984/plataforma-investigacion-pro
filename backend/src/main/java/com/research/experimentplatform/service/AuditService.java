package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.AuditEventDTO;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentAuditAction;
import com.research.experimentplatform.model.ExperimentAuditEvent;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.repository.ExperimentAuditEventRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import com.research.experimentplatform.validation.ValidationMessages;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

// Historial de cambios de un experimento (Fase E del plan).
//
// Regla de diseno: registrar nunca puede tumbar la operacion que se esta auditando. Si el
// historial falla, se deja constancia en el log y la accion del investigador sigue adelante --
// perder una linea de auditoria es malo, pero impedir que alguien acepte una invitacion o
// apruebe una afiliacion por ese motivo seria peor.
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final ExperimentAuditEventRepository auditRepository;
    private final ExperimentRepository experimentRepository;
    private final OwnershipChecker ownershipChecker;

    public AuditService(ExperimentAuditEventRepository auditRepository,
                        ExperimentRepository experimentRepository,
                        OwnershipChecker ownershipChecker) {
        this.auditRepository = auditRepository;
        this.experimentRepository = experimentRepository;
        this.ownershipChecker = ownershipChecker;
    }

    public void record(Experiment experiment, User actor, ExperimentAuditAction action,
                       String targetLabel, String details) {
        try {
            auditRepository.save(new ExperimentAuditEvent(experiment, actor, action, targetLabel, details));
        } catch (RuntimeException e) {
            log.warn("No se pudo registrar el evento de auditoria {} sobre el experimento {}",
                    action, experiment != null ? experiment.getId() : null, e);
        }
    }

    // El historial lo ve cualquier miembro del equipo, incluido el visor: saber quien cambio que
    // es justamente la clase de transparencia que la auditoria persigue.
    public List<AuditEventDTO> listForExperiment(Long experimentId, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.EXPERIMENTO_NO_ENCONTRADO));
        if (!ownershipChecker.canView(experiment, supabaseId)) {
            throw new ForbiddenException("You don't have permission to view this experiment's history");
        }
        return auditRepository.findByExperimentIdOrderByCreatedAtDesc(experimentId).stream()
                .map(e -> new AuditEventDTO(
                        e.getId(), e.getActorEmail(), e.getAction(),
                        e.getTargetLabel(), e.getDetails(), e.getCreatedAt()))
                .toList();
    }
}
