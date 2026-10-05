package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.VerificationRequestStatus;

import java.time.LocalDateTime;

// Solicitud de verificacion de entidad, tal como la ven el solicitante y el equipo de revision.
// Nunca incluye el codigo de confirmacion ni el contenido del documento.
//
// emailSent solo se informa en las respuestas que acaban de enviar un codigo (crear y reenviar).
public record VerificationRequestDTO(
        Long id,
        Long organizationId,
        String organizationName,
        String organizationWebsite,
        boolean organizationVerified,
        String applicantName,
        String applicantAccountEmail,
        String institutionalEmail,
        String position,
        String department,
        String justification,
        String profileUrl,
        VerificationRequestStatus status,
        LocalDateTime emailVerifiedAt,
        String documentFilename,
        Long documentSizeBytes,
        String documentSha256,
        LocalDateTime documentUploadedAt,
        LocalDateTime createdAt,
        LocalDateTime submittedAt,
        String reviewedByEmail,
        LocalDateTime reviewedAt,
        String reviewNote,
        LocalDateTime revokedAt,
        String revokeReason,
        Boolean emailSent) {
}
