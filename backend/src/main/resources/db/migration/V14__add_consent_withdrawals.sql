CREATE TABLE consent_withdrawals (
    id BIGSERIAL PRIMARY KEY,
    enrollment_id BIGINT NOT NULL,
    consent_acceptance_id BIGINT NOT NULL,
    data_disposition_declaration VARCHAR(40) NOT NULL,
    reason VARCHAR(1000),
    withdrawn_at TIMESTAMP NOT NULL,
    participant_supabase_id VARCHAR(255) NOT NULL,
    CONSTRAINT uk_consent_withdrawal_enrollment UNIQUE (enrollment_id),
    CONSTRAINT fk_consent_withdrawal_enrollment
        FOREIGN KEY (enrollment_id) REFERENCES enrollments(id),
    CONSTRAINT fk_consent_withdrawal_acceptance
        FOREIGN KEY (consent_acceptance_id) REFERENCES consent_acceptances(id),
    CONSTRAINT chk_consent_withdrawal_data_declaration CHECK (
        data_disposition_declaration IN (
            'RETAIN_AS_PER_PROTOCOL',
            'STOP_FUTURE_USE',
            'REQUEST_DELETION_REVIEW'
        )
    )
);

CREATE INDEX idx_consent_withdrawals_acceptance
    ON consent_withdrawals(consent_acceptance_id);

COMMENT ON TABLE consent_withdrawals IS
    'Immutable participant declarations withdrawing consent; no row causes automatic data deletion.';
COMMENT ON COLUMN consent_withdrawals.data_disposition_declaration IS
    'Participant declaration requiring protocol, human and where applicable legal review.';
