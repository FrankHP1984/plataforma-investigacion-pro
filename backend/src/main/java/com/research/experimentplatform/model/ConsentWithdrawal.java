package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "consent_withdrawals", uniqueConstraints = {
        @UniqueConstraint(name = "uk_consent_withdrawal_enrollment", columnNames = "enrollment_id")
})
@Getter
@NoArgsConstructor
public class ConsentWithdrawal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enrollment_id", nullable = false, updatable = false)
    private Enrollment enrollment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "consent_acceptance_id", nullable = false, updatable = false)
    private ConsentAcceptance consentAcceptance;

    @Enumerated(EnumType.STRING)
    @Column(name = "data_disposition_declaration", nullable = false, length = 40, updatable = false)
    private ConsentDataDispositionDeclaration dataDispositionDeclaration;

    @Column(length = 1000, updatable = false)
    private String reason;

    @Column(name = "withdrawn_at", nullable = false, updatable = false)
    private LocalDateTime withdrawnAt;

    @Column(name = "participant_supabase_id", nullable = false, updatable = false)
    private String participantSupabaseId;

    public ConsentWithdrawal(Enrollment enrollment, ConsentAcceptance consentAcceptance,
                             ConsentDataDispositionDeclaration dataDispositionDeclaration,
                             String reason, LocalDateTime withdrawnAt, String participantSupabaseId) {
        this.enrollment = enrollment;
        this.consentAcceptance = consentAcceptance;
        this.dataDispositionDeclaration = dataDispositionDeclaration;
        this.reason = reason;
        this.withdrawnAt = withdrawnAt;
        this.participantSupabaseId = participantSupabaseId;
    }
}
