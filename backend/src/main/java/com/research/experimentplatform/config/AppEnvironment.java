package com.research.experimentplatform.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Locale;

// En que entorno corre esta instancia: production, staging o local (APP_ENVIRONMENT).
//
// El mismo codigo se despliega en todos los entornos; lo que cambia es la configuracion. Lo que
// solo debe existir fuera de produccion (el Banco de Pruebas y el rol TESTER) pregunta aqui.
//
// Si la variable falta se asume produccion: olvidar configurarla debe dejar el Banco de Pruebas
// apagado, nunca encendido. Un valor desconocido impide arrancar, para no adivinar.
@Component
public class AppEnvironment {

    public enum Name { PRODUCTION, STAGING, LOCAL }

    // Para @ConditionalOnExpression: true fuera de produccion.
    public static final String TEST_BENCH_ENABLED_EXPRESSION =
            "!'${app.environment:production}'.trim().equalsIgnoreCase('production')";

    private final Name name;

    public AppEnvironment(@Value("${app.environment:production}") String raw) {
        this.name = parse(raw);
    }

    static Name parse(String raw) {
        String valor = (raw == null || raw.isBlank() ? "production" : raw.trim()).toUpperCase(Locale.ROOT);
        try {
            return Name.valueOf(valor);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("APP_ENVIRONMENT desconocido: '" + raw
                    + "'. Valores validos: production, staging, local");
        }
    }

    public Name name() {
        return name;
    }

    public boolean isProduction() {
        return name == Name.PRODUCTION;
    }

    // El Banco de Pruebas (escenarios sinteticos, goteo de respuestas, rol TESTER) solo existe
    // en staging y en local.
    public boolean isTestBenchEnabled() {
        return !isProduction();
    }
}
