package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.AuditEventDTO;
import com.research.experimentplatform.dto.CollaboratorDTO;
import com.research.experimentplatform.dto.CollaboratorRoleRequest;
import com.research.experimentplatform.dto.CreditRolesRequest;
import com.research.experimentplatform.dto.InviteCollaboratorRequest;
import com.research.experimentplatform.service.AuditService;
import com.research.experimentplatform.service.ExperimentCollaboratorService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Fase C: equipo de investigacion de un experimento. Las comprobaciones de rol (solo el PI
// gestiona el equipo) viven en el servicio, no aqui: @PreAuthorize solo garantiza que quien
// llama es un investigador autenticado.
@RestController
@RequestMapping("/api")
@Tag(name = "Equipo de investigación",
        description = "Colaboradores de un experimento: invitar, aceptar, expulsar, transferir")
@PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
public class ExperimentCollaboratorController {

    private final ExperimentCollaboratorService collaboratorService;
    private final AuditService auditService;

    public ExperimentCollaboratorController(ExperimentCollaboratorService collaboratorService,
                                            AuditService auditService) {
        this.collaboratorService = collaboratorService;
        this.auditService = auditService;
    }

    private static String supabaseId(Authentication authentication) {
        return (String) authentication.getDetails();
    }

    // --- Equipo de un experimento ---

    @GetMapping("/experiments/{experimentId}/collaborators")
    public ResponseEntity<List<CollaboratorDTO>> listTeam(@PathVariable Long experimentId,
                                                          Authentication authentication) {
        return ResponseEntity.ok(collaboratorService.listTeam(experimentId, supabaseId(authentication)));
    }

    @PostMapping("/experiments/{experimentId}/collaborators")
    public ResponseEntity<CollaboratorDTO> invite(@PathVariable Long experimentId,
                                                  @Valid @RequestBody InviteCollaboratorRequest request,
                                                  Authentication authentication) {
        CollaboratorDTO created = collaboratorService.invite(experimentId, request, supabaseId(authentication));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/experiments/{experimentId}/collaborators/{collaboratorId}")
    public ResponseEntity<CollaboratorDTO> changeRole(@PathVariable Long experimentId,
                                                      @PathVariable Long collaboratorId,
                                                      @Valid @RequestBody CollaboratorRoleRequest request,
                                                      Authentication authentication) {
        return ResponseEntity.ok(collaboratorService.changeRole(
                experimentId, collaboratorId, request.role(), supabaseId(authentication)));
    }

    // Expulsar a un colaborador o revocar una invitacion pendiente.
    @DeleteMapping("/experiments/{experimentId}/collaborators/{collaboratorId}")
    public ResponseEntity<Void> remove(@PathVariable Long experimentId,
                                       @PathVariable Long collaboratorId,
                                       Authentication authentication) {
        collaboratorService.remove(experimentId, collaboratorId, supabaseId(authentication));
        return ResponseEntity.noContent().build();
    }

    // Abandonar voluntariamente el equipo. El PI no puede: antes debe transferir su rol.
    @DeleteMapping("/experiments/{experimentId}/collaborators/me")
    public ResponseEntity<Void> leave(@PathVariable Long experimentId, Authentication authentication) {
        collaboratorService.leave(experimentId, supabaseId(authentication));
        return ResponseEntity.noContent().build();
    }

    // Transferir la titularidad de investigador principal a otro miembro activo del equipo.
    @PostMapping("/experiments/{experimentId}/collaborators/{collaboratorId}/transfer-pi")
    public ResponseEntity<CollaboratorDTO> transferPrincipalInvestigator(@PathVariable Long experimentId,
                                                                         @PathVariable Long collaboratorId,
                                                                         Authentication authentication) {
        return ResponseEntity.ok(collaboratorService.transferPrincipalInvestigator(
                experimentId, collaboratorId, supabaseId(authentication)));
    }

    // Contribución declarada según CRediT (Fase E). No cambia ningún permiso: cada investigador
    // declara la suya, y el PI puede completarla por el equipo.
    @PutMapping("/experiments/{experimentId}/collaborators/{collaboratorId}/credit-roles")
    public ResponseEntity<CollaboratorDTO> updateCreditRoles(@PathVariable Long experimentId,
                                                             @PathVariable Long collaboratorId,
                                                             @RequestBody CreditRolesRequest request,
                                                             Authentication authentication) {
        return ResponseEntity.ok(collaboratorService.updateCreditRoles(
                experimentId, collaboratorId, request.creditRoles(), supabaseId(authentication)));
    }

    // Historial de cambios del experimento (Fase E). Visible para todo el equipo, incluido el
    // visor: la transparencia sobre quién cambió qué es justo lo que persigue la auditoría.
    @GetMapping("/experiments/{experimentId}/audit")
    public ResponseEntity<List<AuditEventDTO>> auditTrail(@PathVariable Long experimentId,
                                                          Authentication authentication) {
        return ResponseEntity.ok(auditService.listForExperiment(experimentId, supabaseId(authentication)));
    }

    // --- Bandeja del investigador invitado ---

    @GetMapping("/me/invitations")
    public ResponseEntity<List<CollaboratorDTO>> myPendingInvitations(Authentication authentication) {
        return ResponseEntity.ok(collaboratorService.myPendingInvitations(supabaseId(authentication)));
    }

    @PostMapping("/me/invitations/{collaboratorId}/accept")
    public ResponseEntity<CollaboratorDTO> accept(@PathVariable Long collaboratorId,
                                                  Authentication authentication) {
        return ResponseEntity.ok(collaboratorService.accept(collaboratorId, supabaseId(authentication)));
    }

    @PostMapping("/me/invitations/{collaboratorId}/decline")
    public ResponseEntity<CollaboratorDTO> decline(@PathVariable Long collaboratorId,
                                                   Authentication authentication) {
        return ResponseEntity.ok(collaboratorService.decline(collaboratorId, supabaseId(authentication)));
    }
}
