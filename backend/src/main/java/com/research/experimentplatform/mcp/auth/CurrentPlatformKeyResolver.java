package com.research.experimentplatform.mcp.auth;

import org.springframework.stereotype.Component;

/**
 * Mantiene la clave pit_... del investigador autenticado en la request MCP
 * en curso (paso 8 del flujo OAuth). McpBearerAuthFilter la rellena al
 * validar el access_token entrante; PlatformClientConfig la lee para armar
 * el header Authorization de cada llamada saliente a la plataforma.
 */
@Component
public class CurrentPlatformKeyResolver {

    private static final ThreadLocal<String> CURRENT_KEY = new ThreadLocal<>();

    public void set(String pitKey) {
        CURRENT_KEY.set(pitKey);
    }

    public String get() {
        String key = CURRENT_KEY.get();
        if (key == null) {
            throw new IllegalStateException("No hay una clave de plataforma resuelta para esta request.");
        }
        return key;
    }

    public void clear() {
        CURRENT_KEY.remove();
    }
}
