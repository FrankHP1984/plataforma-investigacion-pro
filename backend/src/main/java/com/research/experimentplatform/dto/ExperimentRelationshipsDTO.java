package com.research.experimentplatform.dto;

import java.util.List;

public record ExperimentRelationshipsDTO(boolean applicable, String reason,
                                          List<RelationshipResultDTO> relationships) {

    public static ExperimentRelationshipsDTO notApplicable(String reason) {
        return new ExperimentRelationshipsDTO(false, reason, List.of());
    }
}
