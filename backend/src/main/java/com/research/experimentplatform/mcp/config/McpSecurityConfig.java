package com.research.experimentplatform.mcp.config;

import com.research.experimentplatform.mcp.auth.CurrentPlatformKeyResolver;
import com.research.experimentplatform.mcp.auth.McpBearerAuthFilter;
import com.research.experimentplatform.mcp.auth.repository.OAuthTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Cadena de seguridad separada (mayor prioridad, @Order(1)) solo para las rutas del
 * servidor MCP embebido y su flujo OAuth propio (login delegado a Supabase, tokens
 * opacos, PKCE). No requiere @EnableWebSecurity: ya esta habilitado por
 * com.research.experimentplatform.config.SecurityConfig (@Order(2)), que cubre el
 * resto de rutas (/api/**) con el esquema de autenticacion existente del backend.
 * McpBearerAuthFilter protege especificamente /mcp resolviendo el access_token
 * opaco a la clave pit_ del investigador.
 */
@Configuration
public class McpSecurityConfig {

    @Bean
    @Order(1)
    public SecurityFilterChain mcpSecurityFilterChain(HttpSecurity http, OAuthTokenRepository tokenRepository,
            CurrentPlatformKeyResolver keyResolver,
            @Value("${mcp.public-base-url}") String publicBaseUrl) throws Exception {
        http.securityMatcher("/mcp/**", "/authorize/**", "/token", "/register", "/.well-known/**")
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new McpBearerAuthFilter(tokenRepository, keyResolver,
                                publicBaseUrl + "/.well-known/oauth-protected-resource"),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
