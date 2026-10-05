package com.research.experimentplatform.security;

import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.repository.UserRepository;
import com.research.experimentplatform.service.AdminBootstrapService;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URL;
import java.security.interfaces.ECPublicKey;
import java.util.Date;
import java.util.List;
import java.util.Optional;

@Component
public class SupabaseAuthenticationFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;
    private final AdminBootstrapService adminBootstrapService;

    @Value("${supabase.url}")
    private String supabaseUrl;

    private ECPublicKey ecPublicKey;

    // Evita golpear el endpoint JWKS de Supabase en cada petición cuando la clave no está
    // disponible (p.ej. durante una caída de Supabase): solo se reintenta una vez transcurrido
    // este margen, en vez de en cada request con token entrante.
    private static final long RETRY_COOLDOWN_MILLIS = 60_000;
    private volatile long nextRetryAtMillis = 0;

    // Sin timeout explícito, JWKSet.load() puede bloquear indefinidamente si Supabase no
    // responde, y al ejecutarse en @PostConstruct eso cuelga todo el arranque de Spring
    // (y hace que la plataforma de despliegue mate el contenedor por timeout de arranque).
    private static final int JWKS_CONNECT_TIMEOUT_MILLIS = 5_000;
    private static final int JWKS_READ_TIMEOUT_MILLIS = 5_000;
    private static final int JWKS_SIZE_LIMIT_BYTES = 50_000;

    public SupabaseAuthenticationFilter(UserRepository userRepository, AdminBootstrapService adminBootstrapService) {
        this.userRepository = userRepository;
        this.adminBootstrapService = adminBootstrapService;
    }

    @PostConstruct
    public void init() {
        loadEcPublicKey();
    }

    // Comprobación rápida sin bloquear: solo entra al método synchronized si realmente toca reintentar.
    private void loadEcPublicKeyIfNeeded() {
        if (ecPublicKey != null) return;
        if (System.currentTimeMillis() < nextRetryAtMillis) return;
        loadEcPublicKey();
    }

    private synchronized void loadEcPublicKey() {
        if (ecPublicKey != null) return; // ya la cargó otro hilo mientras esperábamos el lock
        try {
            URL jwksUrl = new URL(supabaseUrl + "/auth/v1/.well-known/jwks.json");
            JWKSet jwkSet = JWKSet.load(jwksUrl, JWKS_CONNECT_TIMEOUT_MILLIS, JWKS_READ_TIMEOUT_MILLIS, JWKS_SIZE_LIMIT_BYTES);
            ECKey ecKey = (ECKey) jwkSet.getKeys().get(0);
            ecPublicKey = ecKey.toECPublicKey();
            logger.info("Clave pública EC cargada desde JWKS: " + supabaseUrl);
        } catch (Exception e) {
            nextRetryAtMillis = System.currentTimeMillis() + RETRY_COOLDOWN_MILLIS;
            logger.error("No se pudo cargar JWKS (próximo reintento en " + (RETRY_COOLDOWN_MILLIS / 1000)
                    + "s): " + e.getMessage());
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);

            // Las claves de acceso personales las gestiona ApiKeyAuthenticationFilter; evita
            // intentar parsearlas como JWT (y loguear un error espurio en cada petición).
            if (token.startsWith(com.research.experimentplatform.service.ApiKeyService.TOKEN_PREFIX)) {
                filterChain.doFilter(request, response);
                return;
            }

            try {
                // Lazy load si el init falló (con cooldown, ver loadEcPublicKeyIfNeeded)
                loadEcPublicKeyIfNeeded();
                if (ecPublicKey == null) {
                    logger.warn("Clave de verificación no disponible (servicio de autenticación "
                            + "degradado): la petición continúa sin autenticar, sujeta a las reglas "
                            + "de autorización por defecto");
                    filterChain.doFilter(request, response);
                    return;
                }

                SignedJWT signedJWT = SignedJWT.parse(token);

                ECDSAVerifier verifier = new ECDSAVerifier(ecPublicKey);
                if (!signedJWT.verify(verifier)) {
                    logger.warn("Firma JWT inválida");
                    filterChain.doFilter(request, response);
                    return;
                }

                JWTClaimsSet claims = signedJWT.getJWTClaimsSet();

                // Verificar expiración
                Date expiration = claims.getExpirationTime();
                if (expiration != null && expiration.before(new Date())) {
                    logger.warn("Token JWT expirado");
                    filterChain.doFilter(request, response);
                    return;
                }

                String supabaseId = claims.getSubject();
                String email = (String) claims.getClaim("email");

                if (supabaseId != null) {
                    Optional<User> user = userRepository.findBySupabaseId(supabaseId);
                    if (user.isPresent() && user.get().isSuspended()) {
                        SuspendedAccountResponse.write(response);
                        return;
                    }
                    user.ifPresent(u -> adminBootstrapService.promoteIfListed(u, isEmailVerified(claims)));
                    List<SimpleGrantedAuthority> authorities = user
                            .map(u -> List.of(new SimpleGrantedAuthority("ROLE_" + u.getRole().name())))
                            .orElseGet(() -> List.of(new SimpleGrantedAuthority("ROLE_AUTHENTICATED")));

                    String principal = email != null ? email : supabaseId;
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(principal, null, authorities);
                    authentication.setDetails(supabaseId);
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                    logger.info("Autenticación OK para: " + principal);
                }

            } catch (Exception e) {
                logger.error("Error validando token JWT: " + e.getMessage());
            }
        }

        filterChain.doFilter(request, response);
    }

    // Supabase marca el correo confirmado en user_metadata.email_verified (y en versiones
    // recientes tambien en la raiz del token). Sin esa marca no se concede ADMIN_EMAILS.
    private static boolean isEmailVerified(JWTClaimsSet claims) {
        try {
            Object raiz = claims.getClaim("email_verified");
            if (Boolean.TRUE.equals(raiz)) {
                return true;
            }
            java.util.Map<String, Object> metadata = claims.getJSONObjectClaim("user_metadata");
            return metadata != null && Boolean.TRUE.equals(metadata.get("email_verified"));
        } catch (java.text.ParseException e) {
            return false;
        }
    }
}
