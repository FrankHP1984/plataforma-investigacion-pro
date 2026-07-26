package com.research.experimentplatform.mcp.auth;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.SignedJWT;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URL;

/**
 * Valida un JWT de Supabase (el mismo que usa plataforma-investigacion-pro,
 * SupabaseAuthenticationFilter) contra el JWKS del proyecto Supabase, y
 * extrae el "sub" (supabaseId). Reimplementado aqui porque este proyecto no
 * comparte codigo con el backend de la plataforma.
 */
@Component
public class SupabaseJwtValidator {

    private final DefaultJWTProcessor<SecurityContext> processor;

    public SupabaseJwtValidator(@Value("${supabase.url}") String supabaseUrl) throws java.net.MalformedURLException {
        URL jwksUrl = new URL(supabaseUrl + "/auth/v1/.well-known/jwks.json");
        JWKSource<SecurityContext> jwkSource = new com.nimbusds.jose.jwk.source.RemoteJWKSet<>(jwksUrl);
        this.processor = new DefaultJWTProcessor<>();
        processor.setJWSTypeVerifier(new com.nimbusds.jose.proc.DefaultJOSEObjectTypeVerifier<>(JOSEObjectType.JWT, null));
        processor.setJWSKeySelector(new JWSVerificationKeySelector<>(
                com.nimbusds.jose.JWSAlgorithm.ES256, jwkSource));
    }

    /**
     * Devuelve el "sub" (supabaseId) si el JWT es valido (firma + expiracion).
     * Lanza IllegalArgumentException si no lo es.
     */
    public String validarYObtenerSupabaseId(String jwt) {
        try {
            SignedJWT signedJWT = SignedJWT.parse(jwt);
            var claims = processor.process(signedJWT, null);
            String subject = claims.getSubject();
            if (subject == null || subject.isBlank()) {
                throw new IllegalArgumentException("El JWT de Supabase no tiene 'sub'.");
            }
            return subject;
        } catch (java.text.ParseException | com.nimbusds.jose.JOSEException e) {
            throw new IllegalArgumentException("JWT de Supabase invalido: " + e.getMessage(), e);
        } catch (com.nimbusds.jose.proc.BadJOSEException e) {
            throw new IllegalArgumentException("JWT de Supabase invalido o expirado.", e);
        }
    }
}
