package com.research.experimentplatform.security;

import com.research.experimentplatform.model.User;
import com.research.experimentplatform.service.ApiKeyService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

// Autentica peticiones que llevan una clave de acceso personal (prefijo "pit_") en vez de un
// JWT de Supabase. Construye el MISMO tipo de Authentication que SupabaseAuthenticationFilter
// (principal=email, authorities=ROLE_x, details=supabaseId), para que OwnershipChecker y el
// resto de controllers funcionen sin saber ni importarles qué filtro autenticó la petición.
@Component
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    private final ApiKeyService apiKeyService;

    public ApiKeyAuthenticationFilter(ApiKeyService apiKeyService) {
        this.apiKeyService = apiKeyService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");

        if (authHeader != null && authHeader.startsWith("Bearer " + ApiKeyService.TOKEN_PREFIX)) {
            String token = authHeader.substring(7);

            Optional<User> user = Optional.empty();
            try {
                user = apiKeyService.authenticateAndTouch(token);
            } catch (Exception e) {
                logger.error("Error validando clave de acceso: " + e.getMessage());
            }
            // Una cuenta suspendida tampoco entra por el MCP con sus claves de acceso.
            if (user.isPresent() && user.get().isSuspended()) {
                SuspendedAccountResponse.write(response);
                return;
            }
            user.ifPresent(this::authenticateAs);
        }

        filterChain.doFilter(request, response);
    }

    private void authenticateAs(User user) {
        List<SimpleGrantedAuthority> authorities =
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));

        String principal = user.getEmail() != null ? user.getEmail() : user.getSupabaseId();
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(principal, null, authorities);
        authentication.setDetails(user.getSupabaseId());
        SecurityContextHolder.getContext().setAuthentication(authentication);
        logger.info("Autenticación OK vía clave de acceso para: " + principal);
    }
}
