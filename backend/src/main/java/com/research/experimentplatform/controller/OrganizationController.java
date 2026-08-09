package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.CreateOrganizationRequest;
import com.research.experimentplatform.dto.OrganizationDTO;
import com.research.experimentplatform.service.OrganizationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/organizations")
@Tag(name = "Organizaciones", description = "Catálogo de organizaciones (universidades, departamentos, institutos...)")
public class OrganizationController {

    private final OrganizationService organizationService;

    public OrganizationController(OrganizationService organizationService) {
        this.organizationService = organizationService;
    }

    @GetMapping
    public ResponseEntity<Page<OrganizationDTO>> searchOrganizations(
            @RequestParam(required = false) String query,
            Pageable pageable) {
        Page<OrganizationDTO> organizations = organizationService.searchOrganizations(query, pageable);
        return ResponseEntity.ok(organizations);
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrganizationDTO> getOrganization(@PathVariable Long id) {
        OrganizationDTO organization = organizationService.getOrganization(id);
        return ResponseEntity.ok(organization);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<OrganizationDTO> createOrganization(
            @Valid @RequestBody CreateOrganizationRequest request,
            Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        OrganizationDTO organization = organizationService.createOrganization(request, supabaseId);
        return ResponseEntity.status(HttpStatus.CREATED).body(organization);
    }
}
