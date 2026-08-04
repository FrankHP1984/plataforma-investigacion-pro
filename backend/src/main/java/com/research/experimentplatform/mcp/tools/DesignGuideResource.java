package com.research.experimentplatform.mcp.tools;

import org.springframework.ai.mcp.annotation.McpResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Expone como recurso MCP la guia metodologica de disenos experimentales, para que el
 * cliente MCP (la IA) la consulte antes de decidir que tipo de diseno crear con
 * {@link ExperimentManagementTools#crearExperimento}. Es una copia local (bundleada en este
 * servidor) del documento que mantiene plataforma-investigacion-pro en
 * local/docs/GUIA-DISENOS-EXPERIMENTALES.md: si esa guia cambia porque cambiaron las reglas de
 * DesignTypeRules, esta copia debe actualizarse a mano.
 */
@Component
public class DesignGuideResource {

    private static final String RESOURCE_PATH = "docs/GUIA-DISENOS-EXPERIMENTALES.md";

    @McpResource(
            uri = "docs://guia-disenos-experimentales",
            name = "guia_disenos_experimentales",
            description = "Guia metodologica para elegir y configurar la estrategia operativa de diseno "
                    + "correcta (entre-sujetos, intra-sujetos, mixto, factorial 2x2, pretest-postest, "
                    + "longitudinal o transversal) antes de usar crear_experimento, agregar_grupo, agregar_fase o "
                    + "activar_experimento. Incluye un arbol de decision segun la pregunta de "
                    + "investigacion del usuario, los requisitos minimos de configuracion de cada "
                    + "diseno (numero de grupos/fases), y las trampas metodologicas mas comunes de cada "
                    + "uno. Explica que BETWEEN_SUBJECTS admite pretest, postest y seguimientos mediante "
                    + "fases, y que los siete valores no agotan todas las dimensiones metodologicas. "
                    + "Documenta measurementRole, measurementKey, dependencias ejecutables y ordenes "
                    + "paralelos por brazo para estudios con mediciones repetidas, y los planes de "
                    + "aleatorizacion simple o por bloques permutados variables, versionados, ocultos "
                    + "y auditables, disponibles para BETWEEN_SUBJECTS. "
                    + "Consultala junto con guia_protocolo_investigacion antes de crear o activar "
                    + "un experimento nuevo, o cuando el usuario no tenga claro que diseno usar.",
            mimeType = "text/markdown"
    )
    public String guiaDisenosExperimentales() {
        try {
            return new ClassPathResource(RESOURCE_PATH).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer " + RESOURCE_PATH + " del classpath", e);
        }
    }
}
