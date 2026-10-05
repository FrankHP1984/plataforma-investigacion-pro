package com.research.experimentplatform.config;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

// Destinatarios a los que puede escribir el backend fuera de produccion (MAIL_ALLOWED_RECIPIENTS),
// para que staging nunca envie un correo a una persona real: una prueba que invite a
// alguien@gmail.com no debe escribirle.
//
// Cada entrada es un correo exacto (ana@ejemplo.com) o un dominio con @ delante (@ejemplo.com,
// que incluye sus subdominios). Separadas por comas.
//
//   - production: no se filtra nada.
//   - staging:    solo la lista; si esta vacia, no sale ningun correo (falla cerrado).
//   - local:      solo se filtra si hay lista (en local los correos los captura Mailpit).
public final class MailRecipientAllowlist {

    private final boolean active;
    private final List<String> entries;

    public MailRecipientAllowlist(AppEnvironment.Name environment, String rawList) {
        this.entries = Arrays.stream(rawList == null ? new String[0] : rawList.split(","))
                .map(String::trim)
                .map(e -> e.toLowerCase(Locale.ROOT))
                .filter(e -> !e.isEmpty())
                .toList();
        this.active = switch (environment) {
            case PRODUCTION -> false;
            case STAGING -> true;
            case LOCAL -> !entries.isEmpty();
        };
    }

    public boolean isActive() {
        return active;
    }

    public boolean allows(String address) {
        if (!active) {
            return true;
        }
        String email = bareAddress(address);
        if (email == null) {
            return false;
        }
        for (String entry : entries) {
            if (entry.startsWith("@")) {
                String domain = entry.substring(1);
                String emailDomain = email.substring(email.indexOf('@') + 1);
                if (emailDomain.equals(domain) || emailDomain.endsWith("." + domain)) {
                    return true;
                }
            } else if (email.equals(entry)) {
                return true;
            }
        }
        return false;
    }

    // Admite "Nombre <correo@dominio>" ademas del correo solo.
    private static String bareAddress(String address) {
        if (address == null) {
            return null;
        }
        String email = address.trim();
        int abre = email.lastIndexOf('<');
        int cierra = email.lastIndexOf('>');
        if (abre >= 0 && cierra > abre) {
            email = email.substring(abre + 1, cierra);
        }
        email = email.trim().toLowerCase(Locale.ROOT);
        return email.contains("@") ? email : null;
    }
}
