package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "protocol_versions", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"protocol_id", "version_number"})
})
@Getter
@Setter
@NoArgsConstructor
public class ProtocolVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "protocol_id", nullable = false, updatable = false)
    private ResearchProtocol protocol;

    @Column(name = "version_number", nullable = false, updatable = false)
    private int versionNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "base_version_id", updatable = false)
    private ProtocolVersion baseVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProtocolVersionStatus status;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(length = 5000)
    private String summary;

    @Column(name = "structured_content", columnDefinition = "text")
    private String structuredContent;

    @Column(name = "amendment_reason", length = 2000, updatable = false)
    private String amendmentReason;

    @Column(name = "created_by", nullable = false, length = 128, updatable = false)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "frozen_by", length = 128)
    private String frozenBy;

    @Column(name = "frozen_at")
    private LocalDateTime frozenAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
