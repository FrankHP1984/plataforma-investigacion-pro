package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.AdminAuditEntryDTO;
import com.research.experimentplatform.service.AdminAuditService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Solo lectura: el registro de administracion no se edita ni se borra desde la aplicacion.
@RestController
@RequestMapping("/api/admin/audit-log")
@Tag(name = "Administración: registro", description = "Acciones realizadas desde el panel de administración")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAuditController {

    private final AdminAuditService auditService;

    public AdminAuditController(AdminAuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    public ResponseEntity<Page<AdminAuditEntryDTO>> list(@PageableDefault(size = 50) Pageable pageable) {
        return ResponseEntity.ok(auditService.list(pageable));
    }
}
