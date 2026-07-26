package com.research.experimentplatform.mcp.auth;

import java.security.SecureRandom;
import java.util.Base64;

/** Genera identificadores opacos aleatorios (codes, access tokens) para el flujo OAuth. */
final class OpaqueTokenGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();

    private OpaqueTokenGenerator() {
    }

    static String generate() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
