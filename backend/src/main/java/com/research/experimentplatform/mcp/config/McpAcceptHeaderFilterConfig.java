package com.research.experimentplatform.mcp.config;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;

/**
 * spring-ai-starter-mcp-server-webmvc 2.0.0 (WebMvcStreamableServerTransportProvider.handlePost)
 * exige el header Accept con MediaType.TEXT_EVENT_STREAM y MediaType.APPLICATION_JSON por
 * igualdad EXACTA (List.contains sobre HttpHeaders.getAccept()). Cualquier parametro extra
 * (";q=0.9", ";charset=utf-8") que un cliente HTTP real anada de forma estandar rompe esa
 * comparacion y el request falla con 400/406 "Invalid Accept headers", aunque el cliente
 * pida perfectamente ambos tipos. Este filtro normaliza el Accept a la forma exacta que la
 * libreria espera, solo para /mcp, antes de que el DispatcherServlet la procese.
 */
@Configuration
public class McpAcceptHeaderFilterConfig {

    @Bean
    public FilterRegistrationBean<Filter> mcpAcceptHeaderNormalizationFilter() {
        FilterRegistrationBean<Filter> registration = new FilterRegistrationBean<>(new AcceptHeaderNormalizingFilter());
        registration.addUrlPatterns("/mcp", "/mcp/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }

    private static class AcceptHeaderNormalizingFilter implements Filter {
        @Override
        public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
                throws IOException, ServletException {
            if (request instanceof HttpServletRequest httpRequest) {
                chain.doFilter(new NormalizedAcceptRequest(httpRequest), response);
                return;
            }
            chain.doFilter(request, response);
        }
    }

    private static class NormalizedAcceptRequest extends HttpServletRequestWrapper {
        private static final String NORMALIZED = "application/json, text/event-stream";

        NormalizedAcceptRequest(HttpServletRequest request) {
            super(request);
        }

        @Override
        public String getHeader(String name) {
            if ("Accept".equalsIgnoreCase(name)) {
                return NORMALIZED;
            }
            return super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            if ("Accept".equalsIgnoreCase(name)) {
                return Collections.enumeration(Collections.singletonList(NORMALIZED));
            }
            return super.getHeaders(name);
        }
    }
}
