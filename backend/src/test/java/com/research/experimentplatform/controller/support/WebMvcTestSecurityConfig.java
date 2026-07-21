package com.research.experimentplatform.controller.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.context.annotation.Bean;

/**
 * Configuración de seguridad mínima para los slices @WebMvcTest de los controllers.
 *
 * <p>No carga el {@code SupabaseAuthenticationFilter} real (que necesitaría el JWKS de Supabase):
 * la autenticación se inyecta en cada petición con el post-processor de {@code TestAuth}. Mantiene
 * {@code @EnableMethodSecurity} para que las anotaciones {@code @PreAuthorize} de los controllers
 * sigan ejerciéndose (p.ej. comprobar que un PARTICIPANT recibe 403).
 */
@TestConfiguration
@EnableMethodSecurity
public class WebMvcTestSecurityConfig {

    @Bean
    SecurityFilterChain testSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }
}
