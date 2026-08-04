package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.SequenceMethod;

import java.util.List;

public record MixedDesignDTO(Long experimentId, SequenceMethod sequenceMethod, Long seed,
                             boolean balanceWithinGroup, DesignFactorDTO betweenFactor,
                             DesignFactorDTO withinFactor, List<StudyEventDTO> events) {
}
