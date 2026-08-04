package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.OrganizationType;

public record OrganizationDTO(
        Long id,
        String name,
        OrganizationType type,
        String rorId,
        Long parentOrganizationId,
        String countryCode,
        String website,
        boolean verified) {
}
