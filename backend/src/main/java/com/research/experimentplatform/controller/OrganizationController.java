package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.CreateOrganizationRequest;
import com.research.experimentplatform.dto.OrganizationDTO;
import com.research.experimentplatform.model.OrganizationLogo;
import com.research.experimentplatform.service.OrganizationLogoService;
import com.research.experimentplatform.service.OrganizationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Duration;

@RestController
@RequestMapping("/api/organizations")
@Tag(name = "Organizaciones", description = "Catálogo de organizaciones (universidades, departamentos, institutos...)")
public class OrganizationController {

    private final OrganizationService organizationService;
    private final OrganizationLogoService logoService;

    public OrganizationController(OrganizationService organizationService, OrganizationLogoService logoService) {
        this.organizationService = organizationService;
        this.logoService = logoService;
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

    // Publico (ver SecurityConfig): la pagina de invitacion lo muestra antes de que el participante
    // tenga cuenta. La URL lleva ?v=<logoUpdatedAt>, asi que puede cachearse mucho tiempo.
    @GetMapping("/{id}/logo")
    public ResponseEntity<byte[]> getLogo(@PathVariable Long id) {
        OrganizationLogo logo = logoService.getLogo(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(logo.getContentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .header("X-Content-Type-Options", "nosniff")
                .body(logo.getData());
    }

    // Solo un representante verificado de la organizacion (o un ADMIN): lo comprueba el servicio.
    @PutMapping(value = "/{id}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<OrganizationDTO> uploadLogo(@PathVariable Long id,
                                                      @RequestParam("file") MultipartFile file,
                                                      Authentication authentication) throws IOException {
        return ResponseEntity.ok(logoService.uploadLogo(id, file.getBytes(), (String) authentication.getDetails()));
    }

    @DeleteMapping("/{id}/logo")
    @PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
    public ResponseEntity<OrganizationDTO> deleteLogo(@PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(logoService.deleteLogo(id, (String) authentication.getDetails()));
    }
}
