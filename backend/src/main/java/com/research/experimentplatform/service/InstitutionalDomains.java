package com.research.experimentplatform.service;

// Comprobaciones de dominio institucional: si un correo pertenece al dominio del sitio web de
// una organizacion. Es una prueba de pertenencia a la entidad, no de autoridad para
// representarla; por eso la verificacion de entidades la combina con un documento firmado y
// con la revision manual de Epistelaris.
public final class InstitutionalDomains {

    private InstitutionalDomains() {
    }

    // Extrae el dominio del sitio web, quitando protocolo, "www.", puerto y ruta.
    // "https://www.ucm.es/estudios" -> "ucm.es"
    public static String domainOf(String website) {
        if (website == null || website.isBlank()) {
            return null;
        }
        String dominio = website.trim().toLowerCase()
                .replaceFirst("^https?://", "")
                .replaceFirst("^www\\.", "");
        int corte = dominio.indexOf('/');
        if (corte >= 0) {
            dominio = dominio.substring(0, corte);
        }
        corte = dominio.indexOf(':');
        if (corte >= 0) {
            dominio = dominio.substring(0, corte);
        }
        return dominio.isBlank() ? null : dominio;
    }

    // Acepta el dominio exacto y sus subdominios: alguien de "@psi.ucm.es" pertenece a "ucm.es",
    // pero "@noucm.es" no debe colarse, de ahi el punto delante del sufijo.
    public static boolean emailBelongsToDomain(String email, String dominioInstitucional) {
        if (email == null || !email.contains("@") || dominioInstitucional == null) {
            return false;
        }
        String dominioCorreo = email.substring(email.indexOf('@') + 1).toLowerCase().trim();
        return dominioCorreo.equals(dominioInstitucional)
                || dominioCorreo.endsWith("." + dominioInstitucional);
    }
}
