package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.AffiliationDTO;
import com.research.experimentplatform.dto.RequestAffiliationRequest;
import com.research.experimentplatform.service.OrganizationAffiliationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Fase D: afiliacion institucional de los experimentos. Quien puede solicitar (el investigador
// principal) y quien puede resolver (un administrador de la organizacion) se comprueba en el
// servicio; aqui @PreAuthorize solo exige estar autenticado como investigador.
@RestController
@RequestMapping("/api")
@Tag(name = "Afiliación institucional",
        description = "Afiliar un experimento a una organización y su aprobación por la institución")
@PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
public class OrganizationAffiliationController {

    private final OrganizationAffiliationService affiliationService;

    public OrganizationAffiliationController(OrganizationAffiliationService affiliationService) {
        this.affiliationService = affiliationService;
    }

    private static String supabaseId(Authentication authentication) {
        return (String) authentication.getDetails();
    }

    // --- Lado del investigador ---

    @GetMapping("/experiments/{experimentId}/organizations")
    public ResponseEntity<List<AffiliationDTO>> listForExperiment(@PathVariable Long experimentId,
                                                                   Authentication authentication) {
        return ResponseEntity.ok(
                affiliationService.listForExperiment(experimentId, supabaseId(authentication)));
    }

    @PostMapping("/experiments/{experimentId}/organizations")
    public ResponseEntity<AffiliationDTO> requestAffiliation(@PathVariable Long experimentId,
                                                              @Valid @RequestBody RequestAffiliationRequest request,
                                                              Authentication authentication) {
        AffiliationDTO created = affiliationService.requestAffiliation(
                experimentId, request.organizationId(), supabaseId(authentication));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    // Retirar la solicitud o desafiliar el experimento de esa organización.
    @DeleteMapping("/experiments/{experimentId}/organizations/{linkId}")
    public ResponseEntity<Void> withdraw(@PathVariable Long experimentId,
                                         @PathVariable Long linkId,
                                         Authentication authentication) {
        affiliationService.withdraw(experimentId, linkId, supabaseId(authentication));
        return ResponseEntity.noContent().build();
    }

    // --- Lado de la organizacion ---

    // Bandeja del administrador: solicitudes pendientes de todas las organizaciones que administra.
    @GetMapping("/me/organization-affiliations")
    public ResponseEntity<List<AffiliationDTO>> pendingForAdmin(Authentication authentication) {
        return ResponseEntity.ok(affiliationService.pendingForAdmin(supabaseId(authentication)));
    }

    @PostMapping("/organization-affiliations/{linkId}/approve")
    public ResponseEntity<AffiliationDTO> approve(@PathVariable Long linkId, Authentication authentication) {
        return ResponseEntity.ok(affiliationService.approve(linkId, supabaseId(authentication)));
    }

    @PostMapping("/organization-affiliations/{linkId}/reject")
    public ResponseEntity<AffiliationDTO> reject(@PathVariable Long linkId, Authentication authentication) {
        return ResponseEntity.ok(affiliationService.reject(linkId, supabaseId(authentication)));
    }

    // Reclamar una organización sin administrador, por dominio de correo institucional.
    @PostMapping("/organizations/{organizationId}/claim")
    public ResponseEntity<Void> claim(@PathVariable Long organizationId, Authentication authentication) {
        affiliationService.claimOrganization(organizationId, supabaseId(authentication));
        return ResponseEntity.noContent().build();
    }
}
