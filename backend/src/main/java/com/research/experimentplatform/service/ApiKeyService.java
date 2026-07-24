package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.ApiKeyDTO;
import com.research.experimentplatform.dto.CreateApiKeyResponse;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.ApiKey;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.repository.ApiKeyRepository;
import com.research.experimentplatform.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

@Service
public class ApiKeyService {

    // Prefijo público del token (no secreto): permite reconocer a simple vista que es una
    // clave de acceso personal y no un JWT, tanto en logs como en el filtro de autenticación.
    public static final String TOKEN_PREFIX = "pit_";

    private static final int RANDOM_BYTES = 32; // 256 bits de entropía
    private static final int PREFIX_VISIBLE_CHARS = 8; // hex chars del azar mostrados en el prefijo
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final ApiKeyRepository apiKeyRepository;
    private final UserRepository userRepository;

    public ApiKeyService(ApiKeyRepository apiKeyRepository, UserRepository userRepository) {
        this.apiKeyRepository = apiKeyRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public CreateApiKeyResponse createApiKey(String supabaseId, String label) {
        User user = userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        byte[] randomBytes = new byte[RANDOM_BYTES];
        SECURE_RANDOM.nextBytes(randomBytes);
        String randomHex = HexFormat.of().formatHex(randomBytes);

        String rawToken = TOKEN_PREFIX + randomHex;
        String prefix = TOKEN_PREFIX + randomHex.substring(0, PREFIX_VISIBLE_CHARS);
        String tokenHash = sha256Hex(rawToken);

        ApiKey apiKey = new ApiKey(user, label, tokenHash, prefix);
        apiKey = apiKeyRepository.save(apiKey);

        // rawToken viaja solo en esta respuesta; a partir de aquí ya no existe en ningún sitio
        // que la plataforma controle salvo en la memoria de quien la reciba ahora mismo.
        return new CreateApiKeyResponse(apiKey.getId(), apiKey.getLabel(), rawToken,
                apiKey.getPrefix(), apiKey.getCreatedAt());
    }

    public List<ApiKeyDTO> listApiKeys(String supabaseId) {
        User user = userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        return apiKeyRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(k -> new ApiKeyDTO(k.getId(), k.getLabel(), k.getPrefix(),
                        k.getCreatedAt(), k.getLastUsedAt(), k.isRevoked()))
                .toList();
    }

    @Transactional
    public void revokeApiKey(Long id, String supabaseId) {
        ApiKey apiKey = apiKeyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("API key not found"));

        if (!apiKey.getUser().getSupabaseId().equals(supabaseId)) {
            throw new ForbiddenException("You don't have permission to revoke this API key");
        }

        apiKey.setRevoked(true);
        apiKeyRepository.save(apiKey);
    }

    // Usado por ApiKeyAuthenticationFilter en cada request. Devuelve el usuario dueño de la
    // clave solo si: 1) existe una fila con ese prefijo, 2) no está revocada, y 3) el hash del
    // token recibido coincide en tiempo constante con el hash guardado.
    @Transactional
    public Optional<User> authenticateAndTouch(String rawToken) {
        if (rawToken == null || !rawToken.startsWith(TOKEN_PREFIX)) {
            return Optional.empty();
        }

        int prefixLength = TOKEN_PREFIX.length() + PREFIX_VISIBLE_CHARS;
        if (rawToken.length() < prefixLength) {
            return Optional.empty();
        }
        String prefix = rawToken.substring(0, prefixLength);
        String candidateHash = sha256Hex(rawToken);

        return apiKeyRepository.findByPrefix(prefix)
                .filter(k -> !k.isRevoked())
                .filter(k -> constantTimeEquals(k.getTokenHash(), candidateHash))
                .map(k -> {
                    k.setLastUsedAt(LocalDateTime.now());
                    apiKeyRepository.save(k);
                    return k.getUser();
                });
    }

    // MessageDigest.isEqual está documentado desde JDK 8 para tardar lo mismo
    // independientemente de en qué posición difieran los arrays: evita filtrar por
    // temporización en qué byte del hash falla la comparación.
    private static boolean constantTimeEquals(String a, String b) {
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 es un algoritmo estándar garantizado por la JVM; no es un caso real de error.
            throw new IllegalStateException("SHA-256 no disponible en esta JVM", e);
        }
    }
}
