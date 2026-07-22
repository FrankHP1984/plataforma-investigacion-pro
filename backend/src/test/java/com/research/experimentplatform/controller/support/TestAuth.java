package com.research.experimentplatform.controller.support;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

/**
 * Helpers para construir una autenticación equivalente a la que produce
 * {@code SupabaseAuthenticationFilter}: principal = email, {@code details} = supabaseId
 * (que es lo que los controllers leen vía {@code authentication.getDetails()}).
 */
public final class TestAuth {

    private TestAuth() {
    }

    public static RequestPostProcessor as(String role, String supabaseId) {
        UsernamePasswordAuthenticationToken token = new UsernamePasswordAuthenticationToken(
                supabaseId + "@test.com",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        token.setDetails(supabaseId);
        return authentication(token);
    }

    public static RequestPostProcessor researcher(String supabaseId) {
        return as("RESEARCHER", supabaseId);
    }

    public static RequestPostProcessor participant(String supabaseId) {
        return as("PARTICIPANT", supabaseId);
    }

    public static RequestPostProcessor admin(String supabaseId) {
        return as("ADMIN", supabaseId);
    }
}
