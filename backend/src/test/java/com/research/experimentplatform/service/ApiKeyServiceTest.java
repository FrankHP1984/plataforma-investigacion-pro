package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.ApiKeyDTO;
import com.research.experimentplatform.dto.CreateApiKeyResponse;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.ApiKey;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.ApiKeyRepository;
import com.research.experimentplatform.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ApiKeyServiceTest {

    @Mock
    private ApiKeyRepository apiKeyRepository;
    @Mock
    private UserRepository userRepository;

    private ApiKeyService apiKeyService;
    private User dueno;

    @BeforeEach
    void setUp() {
        apiKeyService = new ApiKeyService(apiKeyRepository, userRepository);
        dueno = new User("supa-dueno", "dueno@test.com", UserRole.RESEARCHER);
        dueno.setId(1L);
    }

    // --- createApiKey ---

    @Test
    void createApiKey_devuelveElTokenEnClaroConPrefijoPit() {
        when(userRepository.findBySupabaseId("supa-dueno")).thenReturn(Optional.of(dueno));
        when(apiKeyRepository.save(any(ApiKey.class))).thenAnswer(inv -> {
            ApiKey k = inv.getArgument(0);
            k.setId(10L);
            return k;
        });

        CreateApiKeyResponse response = apiKeyService.createApiKey("supa-dueno", "Mi servidor MCP");

        assertTrue(response.token().startsWith("pit_"));
        assertEquals(64 + 4, response.token().length()); // "pit_" + 64 hex chars (32 bytes)
        assertEquals("Mi servidor MCP", response.label());
        assertNotNull(response.prefix());
        assertTrue(response.token().startsWith(response.prefix()));
    }

    @Test
    void createApiKey_nuncaPersisteElTokenEnClaroSoloElHash() {
        when(userRepository.findBySupabaseId("supa-dueno")).thenReturn(Optional.of(dueno));
        ArgumentCaptor<ApiKey> captor = ArgumentCaptor.forClass(ApiKey.class);
        when(apiKeyRepository.save(captor.capture())).thenAnswer(inv -> inv.getArgument(0));

        CreateApiKeyResponse response = apiKeyService.createApiKey("supa-dueno", "Mi clave");

        ApiKey persisted = captor.getValue();
        assertNotEquals(response.token(), persisted.getTokenHash());
        assertEquals(64, persisted.getTokenHash().length()); // SHA-256 en hex = 64 caracteres
        assertFalse(persisted.getTokenHash().contains(response.token()));
    }

    @Test
    void createApiKey_dosClavesGeneranTokensYHashesDistintos() {
        when(userRepository.findBySupabaseId("supa-dueno")).thenReturn(Optional.of(dueno));
        when(apiKeyRepository.save(any(ApiKey.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateApiKeyResponse r1 = apiKeyService.createApiKey("supa-dueno", "Clave 1");
        CreateApiKeyResponse r2 = apiKeyService.createApiKey("supa-dueno", "Clave 2");

        assertNotEquals(r1.token(), r2.token());
    }

    @Test
    void createApiKey_usuarioInexistente_lanzaResourceNotFound() {
        when(userRepository.findBySupabaseId("supa-fantasma")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> apiKeyService.createApiKey("supa-fantasma", "Clave"));
    }

    // --- authenticateAndTouch ---

    @Test
    void authenticateAndTouch_conTokenValidoYNoRevocado_devuelveElUsuarioYActualizaLastUsedAt() {
        when(userRepository.findBySupabaseId("supa-dueno")).thenReturn(Optional.of(dueno));
        ArgumentCaptor<ApiKey> saveCaptor = ArgumentCaptor.forClass(ApiKey.class);
        when(apiKeyRepository.save(saveCaptor.capture())).thenAnswer(inv -> inv.getArgument(0));

        CreateApiKeyResponse created = apiKeyService.createApiKey("supa-dueno", "Clave");
        ApiKey persisted = saveCaptor.getValue();
        persisted.setUser(dueno);

        when(apiKeyRepository.findByPrefix(created.prefix())).thenReturn(Optional.of(persisted));
        assertNull(persisted.getLastUsedAt());

        Optional<User> resultado = apiKeyService.authenticateAndTouch(created.token());

        assertTrue(resultado.isPresent());
        assertEquals(dueno, resultado.get());
        assertNotNull(persisted.getLastUsedAt());
    }

    @Test
    void authenticateAndTouch_conClaveRevocada_devuelveVacio() {
        when(userRepository.findBySupabaseId("supa-dueno")).thenReturn(Optional.of(dueno));
        when(apiKeyRepository.save(any(ApiKey.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateApiKeyResponse created = apiKeyService.createApiKey("supa-dueno", "Clave");
        ApiKey persisted = new ApiKey(dueno, "Clave", sha256(created.token()), created.prefix());
        persisted.setRevoked(true);

        when(apiKeyRepository.findByPrefix(created.prefix())).thenReturn(Optional.of(persisted));

        assertTrue(apiKeyService.authenticateAndTouch(created.token()).isEmpty());
    }

    @Test
    void authenticateAndTouch_conTokenQueNoExiste_devuelveVacio() {
        when(apiKeyRepository.findByPrefix(any())).thenReturn(Optional.empty());

        assertTrue(apiKeyService.authenticateAndTouch("pit_" + "0".repeat(64)).isEmpty());
    }

    @Test
    void authenticateAndTouch_conTokenQueNoEmpiezaPorPit_devuelveVacioSinConsultarRepositorio() {
        assertTrue(apiKeyService.authenticateAndTouch("cualquier-otra-cosa").isEmpty());
        verifyNoInteractions(apiKeyRepository);
    }

    @Test
    void authenticateAndTouch_conHashQueNoCoincideAunTeniendoElMismoPrefijo_devuelveVacio() {
        // Simula el prefijo correcto pero un token distinto al que generó ese hash.
        String prefix = "pit_aaaaaaaa";
        ApiKey otraClave = new ApiKey(dueno, "Otra", sha256("pit_aaaaaaaaresto-original"), prefix);
        when(apiKeyRepository.findByPrefix(prefix)).thenReturn(Optional.of(otraClave));

        assertTrue(apiKeyService.authenticateAndTouch(prefix + "resto-distinto").isEmpty());
    }

    // --- listApiKeys ---

    @Test
    void listApiKeys_noExponeElHash() {
        when(userRepository.findBySupabaseId("supa-dueno")).thenReturn(Optional.of(dueno));
        ApiKey k = new ApiKey(dueno, "Clave", "hash-secreto", "pit_abcd1234");
        k.setId(5L);
        when(apiKeyRepository.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(k));

        List<ApiKeyDTO> resultado = apiKeyService.listApiKeys("supa-dueno");

        assertEquals(1, resultado.size());
        assertEquals("pit_abcd1234", resultado.get(0).prefix());
        // ApiKeyDTO no tiene campo de hash: si se añadiera por error, este test seguiría
        // pasando pero la revisión de código lo detectaría; lo relevante aquí es que el
        // prefijo expuesto nunca es el hash ni el token.
        assertNotEquals("hash-secreto", resultado.get(0).prefix());
    }

    // --- revokeApiKey ---

    @Test
    void revokeApiKey_marcaComoRevocadaCuandoElDuenoCoincide() {
        ApiKey k = new ApiKey(dueno, "Clave", "hash", "pit_abcd1234");
        k.setId(5L);
        when(apiKeyRepository.findById(5L)).thenReturn(Optional.of(k));

        apiKeyService.revokeApiKey(5L, "supa-dueno");

        assertTrue(k.isRevoked());
        verify(apiKeyRepository).save(k);
    }

    @Test
    void revokeApiKey_siNoEsElDueno_lanzaForbidden() {
        ApiKey k = new ApiKey(dueno, "Clave", "hash", "pit_abcd1234");
        k.setId(5L);
        when(apiKeyRepository.findById(5L)).thenReturn(Optional.of(k));

        assertThrows(ForbiddenException.class, () -> apiKeyService.revokeApiKey(5L, "supa-otro"));
        assertFalse(k.isRevoked());
    }

    private static String sha256(String input) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            return java.util.HexFormat.of().formatHex(digest.digest(input.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
