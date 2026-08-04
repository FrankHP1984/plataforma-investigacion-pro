package com.research.experimentplatform.dto;

import java.util.List;

public record FactorialDesignDTO(Long experimentId, Long seed, DesignFactorDTO factorA,
                                 DesignFactorDTO factorB, List<FactorialCellDTO> cells) {}
