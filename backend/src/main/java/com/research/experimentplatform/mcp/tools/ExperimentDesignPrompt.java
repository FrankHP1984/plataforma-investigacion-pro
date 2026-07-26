package com.research.experimentplatform.mcp.tools;

import org.springframework.ai.mcp.annotation.McpArg;
import org.springframework.ai.mcp.annotation.McpPrompt;
import org.springframework.stereotype.Component;

/**
 * Prompt guiado (estilo socratico, una pregunta por turno) para que el
 * modelo ayude a un investigador a disenar un experimento nuevo antes de
 * usar las tools de creacion (crear_experimento, agregar_grupo, etc.). El
 * objetivo es que el investigador nunca tenga que saber de antemano que
 * designType necesita: el propio flujo lo deduce con el.
 */
@Component
public class ExperimentDesignPrompt {

    @McpPrompt(name = "disenar_experimento", title = "Disenar un experimento nuevo",
            description = "Guia paso a paso al investigador para disenar un experimento nuevo "
                    + "(objetivo, tipo de diseno, estructura y preguntas) antes de crear nada en la plataforma.")
    public String disenarExperimento(
            @McpArg(name = "objetivo_investigacion", description = "Idea u objetivo inicial del estudio, si el investigador ya lo mencionó", required = false)
            String objetivoInvestigacion) {

        String contextoPrevio = (objetivoInvestigacion == null || objetivoInvestigacion.isBlank())
                ? ""
                : "\nEl investigador ya mencionó este objetivo inicial: \"" + objetivoInvestigacion + "\". "
                        + "Úsalo como punto de partida del paso 1 en vez de preguntarlo de cero.\n";

        return """
                Vas a ayudar a un investigador a diseñar un experimento nuevo en la Plataforma
                de Investigación. NO llames a crear_experimento, agregar_grupo, agregar_fase ni
                crear_pregunta todavía. Sigue este orden, UNA pregunta por turno, esperando la
                respuesta del investigador antes de continuar al siguiente paso:
                %s
                1. Pregunta cuál es la pregunta de investigación u objetivo del estudio, si aún
                   no lo sabes.

                2. Según la respuesta, pregunta cómo se recogen los datos:
                   - ¿Los MISMOS participantes pasan por todas las condiciones? -> intra-sujetos
                     (WITHIN_SUBJECTS).
                   - ¿Son GRUPOS DISTINTOS de personas, cada uno en una condición? ->
                     entre-sujetos (BETWEEN_SUBJECTS).
                   - ¿Solo hay una medición, en un único momento? -> transversal
                     (CROSS_SECTIONAL).
                   - ¿Se mide antes y después de una intervención, dos veces? ->
                     pretest-postest (PRETEST_POSTTEST).
                   - ¿Se sigue a los participantes durante un periodo largo? ->
                     longitudinal (LONGITUDINAL).
                   Si tienes dudas, consulta el recurso guia_disenos_experimentales antes de
                   preguntar o de decidir.

                3. Con el designType ya decidido, pregunta la estructura mínima que necesita
                   ese diseño (número de grupos y/o fases, fechas si aplica), apoyándote en la
                   tabla de mínimos de la guía. Si el diseño es LONGITUDINAL, recuerda pedir
                   también fecha de fin en todas las fases salvo la última (evita el problema
                   conocido de solapamiento entre fases).

                4. Pregunta qué preguntas o mediciones quiere recoger en cada fase (tipo:
                   texto, número, escala, opción múltiple o booleano).

                5. Antes de crear nada, resume TODO el plan (título, designType, grupos, fases,
                   preguntas) y pide confirmación explícita del investigador. Solo entonces
                   llama a las tools de creación, en este orden: crear_experimento,
                   agregar_grupo (si aplica), agregar_fase, crear_pregunta.
                """.formatted(contextoPrevio);
    }
}
