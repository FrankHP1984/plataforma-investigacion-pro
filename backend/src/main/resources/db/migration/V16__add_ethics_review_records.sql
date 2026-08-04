create table ethics_review_records (
    id                              bigserial primary key,
    experiment_id                   bigint not null references experiments(id) on delete cascade,
    review_body                     varchar(500),
    status                          varchar(40) not null,
    external_reference              varchar(255),
    submitted_on                    date,
    decision_on                     date,
    expires_on                      date,
    approved_consent_version_number integer,
    justification                   varchar(4000),
    notes                           varchar(4000),
    evidence_reference              varchar(2000),
    recorded_by                     varchar(128) not null,
    recorded_at                     timestamp not null default current_timestamp,
    constraint ck_ethics_review_status check (status in (
        'NOT_REQUIRED_JUSTIFIED', 'PENDING', 'APPROVED',
        'APPROVED_WITH_CONDITIONS', 'REJECTED', 'EXPIRED'
    )),
    constraint ck_ethics_review_consent_version check (
        approved_consent_version_number is null or approved_consent_version_number > 0
    ),
    constraint ck_ethics_review_decision_after_submission check (
        submitted_on is null or decision_on is null or decision_on >= submitted_on
    ),
    constraint ck_ethics_review_expiry_after_decision check (
        decision_on is null or expires_on is null or expires_on >= decision_on
    )
);

create index idx_ethics_review_experiment_recorded
    on ethics_review_records(experiment_id, recorded_at desc);

comment on table ethics_review_records is
    'Immutable evidence log of external ethics review decisions. Epistelaris does not grant or certify approval.';
