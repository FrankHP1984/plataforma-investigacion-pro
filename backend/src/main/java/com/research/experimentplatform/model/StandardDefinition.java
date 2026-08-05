package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "standard_definitions", uniqueConstraints = {
        @UniqueConstraint(name = "uq_standard_definition_code_version", columnNames = {"code", "version"})
})
@Getter
@Setter
@NoArgsConstructor
public class StandardDefinition {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80, updatable = false)
    private String code;

    @Column(nullable = false, length = 255, updatable = false)
    private String name;

    @Column(nullable = false, length = 40, updatable = false)
    private String version;

    @Column(name = "publication_date", nullable = false, updatable = false)
    private LocalDate publicationDate;

    @Column(name = "source_url", nullable = false, length = 1000, updatable = false)
    private String sourceUrl;

    @Column(nullable = false, length = 4000, updatable = false)
    private String scope;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StandardDefinitionStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supersedes_id", updatable = false)
    private StandardDefinition supersedes;

    @Column(name = "reviewed_at", nullable = false, updatable = false)
    private Instant reviewedAt;

    @Column(name = "reviewed_by", nullable = false, length = 128, updatable = false)
    private String reviewedBy;
}
