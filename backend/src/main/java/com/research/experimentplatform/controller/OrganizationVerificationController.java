package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.ConfirmEmailCodeRequest;
import com.research.experimentplatform.dto.CreateVerificationRequest;
import com.research.experimentplatform.dto.OrganizationDTO;
import com.research.experimentplatform.dto.VerificationRequestDTO;
import com.research.experimentplatform.service.OrganizationVerificationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

// Lado del solicitante en la verificacion de entidades. Que cada solicitud sea de quien la
// gestiona se comprueba en el servicio.
@RestController
@RequestMapping("/api")
@Tag(name = "Verificación de entidades",
        description = "Solicitar ser representante verificado de una organización")
@PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
public class OrganizationVerificationController {

    private final OrganizationVerificationService verificationService;

    public OrganizationVerificationController(OrganizationVerificationService verificationService) {
        this.verificationService = verificationService;
    }

    private static String supabaseId(Authentication authentication) {
        return (String) authentication.getDetails();
    }

    @PostMapping("/organizations/{organizationId}/verification-requests")
    public ResponseEntity<VerificationRequestDTO> create(@PathVariable Long organizationId,
                                                         @Valid @RequestBody CreateVerificationRequest request,
                                                         Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(verificationService.createRequest(organizationId, request, supabaseId(authentication)));
    }

    @GetMapping("/me/verification-requests")
    public ResponseEntity<List<VerificationRequestDTO>> listMine(Authentication authentication) {
        return ResponseEntity.ok(verificationService.listMine(supabaseId(authentication)));
    }

    // Organizaciones de las que soy representante activo: las que me dejan gestionar su logo.
    @GetMapping("/me/represented-organizations")
    public ResponseEntity<List<OrganizationDTO>> represented(Authentication authentication) {
        return ResponseEntity.ok(verificationService.listRepresentedOrganizations(supabaseId(authentication)));
    }

    @PostMapping("/verification-requests/{requestId}/confirm-email")
    public ResponseEntity<VerificationRequestDTO> confirmEmail(@PathVariable Long requestId,
                                                               @Valid @RequestBody ConfirmEmailCodeRequest request,
                                                               Authentication authentication) {
        return ResponseEntity.ok(
                verificationService.confirmEmail(requestId, request.code(), supabaseId(authentication)));
    }

    @PostMapping("/verification-requests/{requestId}/resend-code")
    public ResponseEntity<VerificationRequestDTO> resendCode(@PathVariable Long requestId,
                                                             Authentication authentication) {
        return ResponseEntity.ok(verificationService.resendCode(requestId, supabaseId(authentication)));
    }

    @PutMapping(value = "/verification-requests/{requestId}/document",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<VerificationRequestDTO> uploadDocument(@PathVariable Long requestId,
                                                                 @RequestParam("file") MultipartFile file,
                                                                 Authentication authentication) throws IOException {
        return ResponseEntity.ok(verificationService.uploadDocument(
                requestId, file.getOriginalFilename(), file.getBytes(), supabaseId(authentication)));
    }

    // Retirar una solicitud que aun no se ha resuelto.
    @DeleteMapping("/verification-requests/{requestId}")
    public ResponseEntity<Void> withdraw(@PathVariable Long requestId, Authentication authentication) {
        verificationService.withdraw(requestId, supabaseId(authentication));
        return ResponseEntity.noContent().build();
    }
}
