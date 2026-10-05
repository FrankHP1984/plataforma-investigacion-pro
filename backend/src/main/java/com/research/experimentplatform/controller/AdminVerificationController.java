package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.ReviewDecisionRequest;
import com.research.experimentplatform.dto.RevokeRepresentativeRequest;
import com.research.experimentplatform.dto.VerificationRequestDTO;
import com.research.experimentplatform.model.VerificationRequestStatus;
import com.research.experimentplatform.service.OrganizationVerificationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

// Revision de las solicitudes de verificacion de entidades por el equipo de Epistelaris. Es la
// unica parte de la API reservada al rol ADMIN.
@RestController
@RequestMapping("/api/admin/verification-requests")
@Tag(name = "Administración: verificación de entidades",
        description = "Revisar, aprobar, rechazar y revocar representantes de organizaciones")
@PreAuthorize("hasRole('ADMIN')")
public class AdminVerificationController {

    private final OrganizationVerificationService verificationService;

    public AdminVerificationController(OrganizationVerificationService verificationService) {
        this.verificationService = verificationService;
    }

    private static String supabaseId(Authentication authentication) {
        return (String) authentication.getDetails();
    }

    @GetMapping
    public ResponseEntity<List<VerificationRequestDTO>> list(
            @RequestParam(defaultValue = "UNDER_REVIEW") VerificationRequestStatus status) {
        return ResponseEntity.ok(verificationService.listByStatus(status));
    }

    // Se sirve como descarga y no en linea, para que el navegador no lo abra dentro del origen de
    // la aplicacion.
    @GetMapping("/{requestId}/document")
    public ResponseEntity<byte[]> document(@PathVariable Long requestId) {
        OrganizationVerificationService.VerificationDocument documento = verificationService.getDocument(requestId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(documento.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(documento.filename(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(documento.data());
    }

    @PostMapping("/{requestId}/approve")
    public ResponseEntity<VerificationRequestDTO> approve(@PathVariable Long requestId,
                                                          @Valid @RequestBody(required = false) ReviewDecisionRequest request,
                                                          Authentication authentication) {
        return ResponseEntity.ok(verificationService.approve(
                requestId, request != null ? request.note() : null, supabaseId(authentication)));
    }

    @PostMapping("/{requestId}/reject")
    public ResponseEntity<VerificationRequestDTO> reject(@PathVariable Long requestId,
                                                         @Valid @RequestBody ReviewDecisionRequest request,
                                                         Authentication authentication) {
        return ResponseEntity.ok(verificationService.reject(requestId, request.note(), supabaseId(authentication)));
    }

    @PostMapping("/{requestId}/revoke")
    public ResponseEntity<VerificationRequestDTO> revoke(@PathVariable Long requestId,
                                                         @Valid @RequestBody RevokeRepresentativeRequest request,
                                                         Authentication authentication) {
        return ResponseEntity.ok(verificationService.revoke(
                requestId, request.reason(), request.revokeApprovals(), supabaseId(authentication)));
    }
}
