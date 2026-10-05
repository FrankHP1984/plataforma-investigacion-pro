package com.research.experimentplatform.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

// Fuera de produccion, todas las respuestas del backend piden a los buscadores que no las
// indexen. Es una de las capas que mantienen staging fuera de la vista del publico; las otras
// son el registro cerrado en su Supabase y el noindex del frontend (ver PLAN_ENTORNO_STAGING.md).
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class NonProductionHeadersFilter extends OncePerRequestFilter {

    private final boolean production;

    // Lee la propiedad en vez de depender del bean AppEnvironment: los filtros tambien se cargan
    // en los tests de controladores (@WebMvcTest), que no crean ese bean.
    public NonProductionHeadersFilter(@Value("${app.environment:production}") String environment) {
        this.production = AppEnvironment.parse(environment) == AppEnvironment.Name.PRODUCTION;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!production) {
            response.setHeader("X-Robots-Tag", "noindex, nofollow");
        }
        filterChain.doFilter(request, response);
    }
}
