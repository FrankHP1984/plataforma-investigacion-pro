package com.research.experimentplatform.security;

import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

// Respuesta para una cuenta suspendida, comun a las dos vias de autenticacion (token de Supabase
// y clave de acceso del MCP). El campo "code" permite al frontend mostrar la pagina de cuenta
// suspendida en lugar de un error generico.
final class SuspendedAccountResponse {

    static final String CODE = "ACCOUNT_SUSPENDED";

    private SuspendedAccountResponse() {
    }

    static void write(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"status\":403,\"code\":\"" + CODE + "\",\"message\":\""
                + ValidationMessages.ADMIN_CUENTA_SUSPENDIDA + "\"}");
    }
}
