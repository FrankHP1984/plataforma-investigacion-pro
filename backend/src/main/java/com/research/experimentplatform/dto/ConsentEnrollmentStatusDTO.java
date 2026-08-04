package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.EnrollmentStatus;

import java.time.LocalDateTime;

public record ConsentEnrollmentStatusDTO(
        Long enrollmentId,
        Long participantId,
        String participantName,
        EnrollmentStatus enrollmentStatus,
        Integer acceptedVersionNumber,
        LocalDateTime acceptedAt,
        boolean currentVersionAccepted
) {}
