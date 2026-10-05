package com.research.experimentplatform.config;

import com.research.experimentplatform.security.ApiKeyAuthenticationFilter;
import com.research.experimentplatform.security.SupabaseAuthenticationFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final SupabaseAuthenticationFilter supabaseAuthenticationFilter;
    private final ApiKeyAuthenticationFilter apiKeyAuthenticationFilter;

    @Value("${cors.allowed-origins:http://localhost:3000,http://localhost:5173}")
    private String allowedOrigins;

    public SecurityConfig(SupabaseAuthenticationFilter supabaseAuthenticationFilter,
                           ApiKeyAuthenticationFilter apiKeyAuthenticationFilter) {
        this.supabaseAuthenticationFilter = supabaseAuthenticationFilter;
        this.apiKeyAuthenticationFilter = apiKeyAuthenticationFilter;
    }

    @Bean
    @Order(2)
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher("/**")
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/",
                                "/error",
                                "/healthz"
                        ).permitAll()
                        // GET /api/invitations/{token} es público para que el participante
                        // pueda ver los detalles del experimento y el contrato antes de autenticarse
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/invitations/*").permitAll()
                        // Rechazar tampoco exige cuenta: basta con tener el enlace de la invitacion
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/invitations/*/decline").permitAll()
                        // El logo de una organizacion aparece en la pagina publica de invitacion
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/organizations/*/logo").permitAll()
                        // El formulario de contacto de la Landing lo rellena gente sin cuenta todavía
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/contact").permitAll()
                        // /api/users/sync requiere token válido de Supabase pero no rol específico
                        .requestMatchers("/api/users/sync").authenticated()
                        .anyRequest().authenticated()
                )
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                // Filtro que valida claves de acceso personales (prefijo "pit_")
                .addFilterBefore(apiKeyAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                // Filtro que valida tokens de Supabase
                .addFilterBefore(supabaseAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    // Al ser @Component, Spring Boot los registraría TAMBIÉN como filtros de servlet
    // globales (/*) además de en esta cadena de seguridad, ejecutándose incluso en rutas
    // como /mcp/** que tienen su propia SecurityFilterChain (McpSecurityConfig, @Order(1))
    // y usan tokens opacos en vez de JWT. Eso provocaba que SupabaseAuthenticationFilter
    // intentara parsear esos tokens como JWT y logueara "Missing part delimiters" en cada
    // petición MCP. Deshabilitamos el auto-registro para que solo se ejecuten aquí.
    @Bean
    public FilterRegistrationBean<SupabaseAuthenticationFilter> supabaseAuthenticationFilterRegistration() {
        FilterRegistrationBean<SupabaseAuthenticationFilter> registration =
                new FilterRegistrationBean<>(supabaseAuthenticationFilter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public FilterRegistrationBean<ApiKeyAuthenticationFilter> apiKeyAuthenticationFilterRegistration() {
        FilterRegistrationBean<ApiKeyAuthenticationFilter> registration =
                new FilterRegistrationBean<>(apiKeyAuthenticationFilter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of(allowedOrigins.split(",")));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
