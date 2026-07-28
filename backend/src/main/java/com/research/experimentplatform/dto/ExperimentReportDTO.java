package com.research.experimentplatform.dto;

import java.util.List;

// Reporte de texto plano generado formateando en estilo APA los resultados YA calculados por el
// resto de endpoints de /stats (nunca se recalcula nada aquí, solo se da formato). Los p-valores
// se muestran con la misma precisión de 2 decimales con la que ya se calculan en el resto del
// panel, no con los 3 decimales habituales en APA (esa precisión ya se perdió en el redondeo
// previo, y no tiene sentido fingir más precisión de la que hay).
public record ExperimentReportDTO(String experimentTitle, String generatedAt,
                                   List<ReportSectionDTO> sections) {
}
