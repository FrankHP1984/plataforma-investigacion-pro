package com.research.experimentplatform.dto;

import java.util.List;

public record ConsentCoverageDTO(
        Long experimentId,
        Long currentVersionId,
        Integer currentVersionNumber,
        boolean currentVersionRequiresReconsent,
        int totalEnrollments,
        int acceptedCurrentVersion,
        int pendingCurrentVersion,
        List<ConsentEnrollmentStatusDTO> enrollments
) {}
