package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;

@Entity
@Table(name = "api_keys")
@Getter
@Setter
@NoArgsConstructor
public class ApiKey {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String label;

    // SHA-256 en hex del token completo. Nunca se guarda el token en claro.
    @Column(name = "token_hash", nullable = false, unique = true)
    private String tokenHash;

    // "pit_" + primeros 8 hex del token. Solo para localizar la fila rápido; no es secreto.
    @Column(nullable = false, length = 20)
    private String prefix;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime lastUsedAt;

    @Column(nullable = false)
    private boolean revoked = false;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public ApiKey(User user, String label, String tokenHash, String prefix) {
        this.user = user;
        this.label = label;
        this.tokenHash = tokenHash;
        this.prefix = prefix;
    }
}
