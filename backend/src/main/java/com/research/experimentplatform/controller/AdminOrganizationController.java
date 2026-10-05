package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.AdminOrganizationDTO;
import com.research.experimentplatform.dto.AdminReasonRequest;
import com.research.experimentplatform.dto.AdminUpdateOrganizationRequest;
import com.research.experimentplatform.dto.MergeOrganizationRequest;
import com.research.experimentplatform.service.AdminOrganizationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/organizations")
@Tag(name = "Administración: organizaciones", description = "Corregir, fusionar y retirar organizaciones del catálogo")
@PreAuthorize("hasRole('ADMIN')")
public class AdminOrganizationController {

    private final AdminOrganizationService adminOrganizationService;

    public AdminOrganizationController(AdminOrganizationService adminOrganizationService) {
        this.adminOrganizationService = adminOrganizationService;
    }

    private static String supabaseId(Authentication authentication) {
        return (String) authentication.getDetails();
    }

    @GetMapping
    public ResponseEntity<Page<AdminOrganizationDTO>> search(
            @RequestParam(required = false) String query,
            @PageableDefault(size = 25, sort = "name") Pageable pageable) {
        return ResponseEntity.ok(adminOrganizationService.search(query, pageable));
    }

    @PutMapping("/{organizationId}")
    public ResponseEntity<AdminOrganizationDTO> update(@PathVariable Long organizationId,
                                                       @Valid @RequestBody AdminUpdateOrganizationRequest request,
                                                       Authentication authentication) {
        return ResponseEntity.ok(adminOrganizationService.update(organizationId, request, supabaseId(authentication)));
    }

    // Fusiona la organizacion de la ruta (el duplicado) en la indicada en el cuerpo.
    @PostMapping("/{organizationId}/merge")
    public ResponseEntity<AdminOrganizationDTO> merge(@PathVariable Long organizationId,
                                                      @Valid @RequestBody MergeOrganizationRequest request,
                                                      Authentication authentication) {
        return ResponseEntity.ok(adminOrganizationService.merge(
                organizationId, request.targetOrganizationId(), request.reason(), supabaseId(authentication)));
    }

    @PostMapping("/{organizationId}/retire")
    public ResponseEntity<AdminOrganizationDTO> retire(@PathVariable Long organizationId,
                                                       @Valid @RequestBody AdminReasonRequest request,
                                                       Authentication authentication) {
        return ResponseEntity.ok(adminOrganizationService.retire(organizationId, request.reason(), supabaseId(authentication)));
    }
}
