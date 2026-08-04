package com.research.experimentplatform.mcp.tools;

import org.springframework.ai.mcp.annotation.McpResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Expone la capa metodologica transversal del MCP. La guia de protocolo complementa a
 * {@link DesignGuideResource}: una decide como construir un estudio riguroso y la otra traduce
 * esa decision a uno de los cinco tipos de diseno implementados por Epistelaris.
 */
@Component
public class ResearchProtocolGuideResource {

    private static final String RESOURCE_PATH = "docs/GUIA-PROTOCOLO-INVESTIGACION.md";

    @McpResource(
            uri = "docs://guia-protocolo-investigacion",
            name = "guia_protocolo_investigacion",
            description = "Guia metodologica integral para convertir una idea de investigacion con "
                    + "participantes humanos en un protocolo riguroso antes de crear o activar un "
                    + "experimento. Cubre pregunta, hipotesis, desenlaces, efecto de interes, muestra, "
                    + "asignacion, cegamiento, medicion, sesgos, datos faltantes, analisis, etica, "
                    + "consentimiento, proteccion de datos, preregistro y reproducibilidad. Incluye "
                    + "puertas de calidad, un semaforo de decision y los limites reales de Epistelaris. "
                    + "Consultala junto con guia_disenos_experimentales siempre que el usuario quiera "
                    + "disenar, crear, auditar o activar un estudio.",
            mimeType = "text/markdown"
    )
    public String guiaProtocoloInvestigacion() {
        try {
            return new ClassPathResource(RESOURCE_PATH).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer " + RESOURCE_PATH + " del classpath", e);
        }
    }
}
