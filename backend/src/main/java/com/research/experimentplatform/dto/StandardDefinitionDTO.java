package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.StandardDefinitionStatus;

import java.time.Instant;
import java.time.LocalDate;

public record StandardDefinitionDTO(
        Long id,
        String code,
        String name,
        String version,
        LocalDate publicationDate,
        String sourceUrl,
        String scope,
        StandardDefinitionStatus status,
        Long supersedesId,
        Instant reviewedAt,
        String reviewedBy,
        long itemCount
) {}
