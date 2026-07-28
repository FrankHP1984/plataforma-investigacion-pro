package com.research.experimentplatform.dto;

import java.util.List;

// n = número de participantes con respuesta completa (en todos los ítems de la escala). cronbachAlpha
// es null si n<2 (sin varianza suficiente para calcularlo con sentido). compositeScore es la media
// de los ítems (ya invertidos donde corresponda) por participante, resumida con el mismo
// NumericSummaryDTO que el resto del panel.
public record ScaleReliabilityDTO(Long scaleId, String scaleName, int itemCount, long n,
                                   Double cronbachAlpha, List<ScaleItemStatDTO> items,
                                   NumericSummaryDTO compositeScore) {
}
