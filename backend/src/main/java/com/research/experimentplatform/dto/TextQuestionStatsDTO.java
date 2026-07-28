package com.research.experimentplatform.dto;

import java.util.List;

// avgWordCount es null si la pregunta todavía no tiene respuestas. topWords son, como máximo,
// las 10 palabras más frecuentes tras quitar stopwords en español y palabras de 2 letras o menos.
public record TextQuestionStatsDTO(Long questionId, String questionText, long responseCount,
                                    Double avgWordCount, List<WordFrequencyDTO> topWords) {
}
