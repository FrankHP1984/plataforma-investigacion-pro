package com.research.experimentplatform.mcp.client;

/**
 * Representa un error devuelto por la Plataforma de Investigacion (HTTP 4xx/5xx),
 * con un mensaje ya pensado para mostrarse a la IA/usuario, no una traza tecnica.
 */
public class PlatformApiException extends RuntimeException {

    private final int statusCode;

    public PlatformApiException(int statusCode, String userFacingMessage) {
        super(userFacingMessage);
        this.statusCode = statusCode;
    }

    public int statusCode() {
        return statusCode;
    }
}
