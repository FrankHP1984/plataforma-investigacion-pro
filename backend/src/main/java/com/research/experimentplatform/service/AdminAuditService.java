package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.AdminAuditEntryDTO;
import com.research.experimentplatform.model.AdminAction;
import com.research.experimentplatform.model.AdminAuditEntry;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.repository.AdminAuditEntryRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

// Registro de las acciones del panel de administracion. Se escribe en la misma transaccion que
// la accion: si la accion se deshace, su entrada tambien, y no hay accion sin entrada.
@Service
public class AdminAuditService {

    public static final String TARGET_USER = "USER";
    public static final String TARGET_ORGANIZATION = "ORGANIZATION";
    public static final String TARGET_VERIFICATION = "VERIFICATION_REQUEST";

    private final AdminAuditEntryRepository repository;

    public AdminAuditService(AdminAuditEntryRepository repository) {
        this.repository = repository;
    }

    public void record(User actor, AdminAction action, String targetType, Long targetId, String targetLabel,
                       String summary, String reason) {
        AdminAuditEntry entry = new AdminAuditEntry();
        entry.setActor(actor);
        entry.setActorEmail(actor != null ? actor.getEmail() : null);
        entry.setAction(action);
        entry.setTargetType(targetType);
        entry.setTargetId(targetId);
        entry.setTargetLabel(truncate(targetLabel, 320));
        entry.setSummary(truncate(summary, 1000));
        entry.setReason(truncate(reason, 2000));
        repository.save(entry);
    }

    public Page<AdminAuditEntryDTO> list(Pageable pageable) {
        return repository.findAllByOrderByCreatedAtDesc(pageable).map(e -> new AdminAuditEntryDTO(
                e.getId(), e.getActorEmail(), e.getAction(), e.getTargetType(), e.getTargetId(),
                e.getTargetLabel(), e.getSummary(), e.getReason(), e.getCreatedAt()));
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
