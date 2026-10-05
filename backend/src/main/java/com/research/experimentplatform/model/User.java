package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private String supabaseId;

    @Column(nullable = false, unique = true)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserRole role;

    private String firstName;
    private String lastName;
    private String institution;
    private String department;
    private String position;

    @Column(length = 1000)
    private String bio;

    private String orcidId;
    private String language;
    private String timezone;
    private String researchArea;
    private String preferredDesign;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private boolean isSynthetic = false;

    // Suspension decidida desde el panel de administracion: bloquea el acceso (web y claves del
    // MCP) sin borrar nada. Null mientras la cuenta esta activa.
    @Column(name = "suspended_at")
    private LocalDateTime suspendedAt;

    @Column(name = "suspended_reason", length = 500)
    private String suspendedReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "suspended_by_user_id")
    private User suspendedBy;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public boolean isSuspended() {
        return suspendedAt != null;
    }

    public User(String supabaseId, String email, UserRole role) {
        this.supabaseId = supabaseId;
        this.email = email;
        this.role = role;
    }
}
