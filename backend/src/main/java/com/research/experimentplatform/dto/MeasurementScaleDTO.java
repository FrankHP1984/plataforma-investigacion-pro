package com.research.experimentplatform.dto;

import java.util.List;

public record MeasurementScaleDTO(Long id, String name, Long experimentId, List<ScaleItemDTO> items) {
}
