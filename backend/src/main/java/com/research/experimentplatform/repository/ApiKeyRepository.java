package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.ApiKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ApiKeyRepository extends JpaRepository<ApiKey, Long> {

    // JOIN FETCH: el User se necesita fuera de la transacción (en ApiKeyAuthenticationFilter),
    // así que se carga aquí mismo para evitar un LazyInitializationException al leer
    // user.getEmail()/getSupabaseId() con la sesión de Hibernate ya cerrada.
    // El prefijo no tiene restricción de unicidad en BD (es de solo 8 hex, ~32 bits de entropía);
    // en el caso astronómicamente improbable de colisión, el filtro que compara el hash completo
    // en tiempo constante sigue siendo la barrera de seguridad real, no esta búsqueda.
    @Query("SELECT k FROM ApiKey k JOIN FETCH k.user WHERE k.prefix = :prefix")
    Optional<ApiKey> findByPrefix(String prefix);

    List<ApiKey> findByUserIdOrderByCreatedAtDesc(Long userId);
}
