package com.research.experimentplatform.dto;

import java.util.List;

public record FactorialDesignDTO(Long experimentId, Long seed, List<DesignFactorDTO> factors,
                                 List<FactorialCellDTO> cells) {}
