package com.research.experimentplatform.mcp.client;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Cliente HTTP hacia la Plataforma de Investigacion. Todas las llamadas usan la clave de
 * acceso personal configurada en {@code platform.api-key} (adjuntada por RestClient como
 * cabecera Authorization). Traduce los errores HTTP de la plataforma en
 * {@link PlatformApiException} con un mensaje claro para la IA, en vez de dejar propagar
 * excepciones tecnicas (HttpClientErrorException, etc). La plataforma responde siempre los
 * errores como {"status":.., "message":".."}, incluidos los de validacion (@Valid) y los de
 * reglas de negocio (BadRequestException) - por eso alcanza con leer el campo "message".
 * Tambien traduce fallos de conexion (plataforma caida, URL mal configurada) que de otro
 * modo se filtrarian como una excepcion cruda de framework en vez de un mensaje claro.
 */
@Component
public class PlatformClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String baseUrl;

    public PlatformClient(RestClient platformRestClient, ObjectMapper objectMapper,
            com.research.experimentplatform.mcp.config.PlatformProperties platformProperties) {
        this.restClient = platformRestClient;
        this.objectMapper = objectMapper;
        this.baseUrl = platformProperties.baseUrl();
    }

    /** GET generico. Devuelve el cuerpo de la respuesta como JsonNode. */
    public JsonNode get(String uri) {
        return handle(() -> restClient.get().uri(uri).retrieve(), uri);
    }

    /** POST generico con cuerpo JSON. Devuelve el cuerpo de la respuesta como JsonNode. */
    public JsonNode post(String uri, Object body) {
        return handle(() -> restClient.post().uri(uri).contentType(MediaType.APPLICATION_JSON).body(body).retrieve(), uri);
    }

    /** PUT generico con cuerpo JSON. Devuelve el cuerpo de la respuesta como JsonNode. */
    public JsonNode put(String uri, Object body) {
        return handle(() -> restClient.put().uri(uri).contentType(MediaType.APPLICATION_JSON).body(body).retrieve(), uri);
    }

    /** PATCH generico con cuerpo JSON. Devuelve el cuerpo de la respuesta como JsonNode. */
    public JsonNode patch(String uri, Object body) {
        return handle(() -> restClient.patch().uri(uri).contentType(MediaType.APPLICATION_JSON).body(body).retrieve(), uri);
    }

    private JsonNode handle(java.util.function.Supplier<RestClient.ResponseSpec> requestSupplier, String uri) {
        try {
            return requestSupplier.get()
                    .onStatus(status -> status.value() == 401, (req, res) -> {
                        throw new PlatformApiException(401,
                                "No autorizado: la clave de acceso (platform.api-key) no es valida o no fue enviada. "
                                        + "Genera una clave nueva en la plataforma (Ajustes > Claves de acceso) y "
                                        + "configurala en PLATFORM_API_KEY.");
                    })
                    .onStatus(status -> status.value() == 403, (req, res) -> {
                        throw new PlatformApiException(403,
                                "Acceso denegado: la clave de acceso es valida pero el usuario no tiene permiso "
                                        + "para realizar esta operacion sobre este recurso.");
                    })
                    .onStatus(status -> status.value() == 404, (req, res) -> {
                        throw new PlatformApiException(404,
                                "No encontrado: el recurso solicitado (" + uri + ") no existe en la plataforma.");
                    })
                    .onStatus(status -> status.isError(), (req, res) -> {
                        String detail = readMessage(res.getBody());
                        throw new PlatformApiException(res.getStatusCode().value(),
                                "La plataforma respondio con un error (" + res.getStatusCode().value() + ")"
                                        + (detail != null ? ": " + detail : "."));
                    })
                    .body(JsonNode.class);
        } catch (ResourceAccessException e) {
            throw new PlatformApiException(0,
                    "No se pudo conectar con la plataforma en " + baseUrl + " (" + uri + "). Verifica que el "
                            + "backend este corriendo y que platform.base-url apunte al host y puerto "
                            + "correctos.");
        }
    }

    private String readMessage(java.io.InputStream body) {
        try {
            JsonNode node = objectMapper.readTree(body);
            JsonNode message = node.get("message");
            return message != null ? message.asText() : null;
        } catch (RuntimeException e) {
            return null;
        }
    }
}
