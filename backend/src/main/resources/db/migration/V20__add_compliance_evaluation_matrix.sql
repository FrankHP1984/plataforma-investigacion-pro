create table compliance_evaluations (
    id                       bigserial primary key,
    experiment_id            bigint not null references experiments(id) on delete cascade,
    protocol_version_id      bigint not null references protocol_versions(id),
    standard_definition_id   bigint not null references standard_definitions(id),
    standard_code_snapshot   varchar(80) not null,
    standard_version_snapshot varchar(40) not null,
    revision_number          integer not null,
    previous_evaluation_id   bigint references compliance_evaluations(id),
    is_current               boolean not null default true,
    change_reason            varchar(1000),
    created_by               varchar(128) not null,
    created_at               timestamp not null default current_timestamp,
    constraint uq_compliance_evaluation_revision unique
        (protocol_version_id, standard_definition_id, revision_number),
    constraint ck_compliance_revision_positive check (revision_number > 0),
    constraint ck_compliance_previous_revision check (
        (revision_number = 1 and previous_evaluation_id is null)
        or (revision_number > 1 and previous_evaluation_id is not null)
    )
);

create unique index uq_compliance_current_evaluation
    on compliance_evaluations(protocol_version_id, standard_definition_id)
    where is_current;

create index idx_compliance_evaluations_experiment
    on compliance_evaluations(experiment_id, created_at desc);

create table compliance_item_results (
    id                           bigserial primary key,
    evaluation_id                bigint not null references compliance_evaluations(id) on delete cascade,
    standard_item_id             bigint not null references standard_items(id),
    item_code_snapshot           varchar(100) not null,
    item_title_snapshot          varchar(500) not null,
    requirement_snapshot         text,
    status                       varchar(30) not null,
    applicability_decision       varchar(20) not null,
    applicability_justification  varchar(2000),
    assessed_by                  varchar(128),
    assessed_at                  timestamp,
    constraint uq_compliance_item_per_evaluation unique (evaluation_id, standard_item_id),
    constraint ck_compliance_item_status check
        (status in ('PENDING', 'COVERED', 'NOT_APPLICABLE', 'NOT_EVALUABLE')),
    constraint ck_compliance_applicability check
        (applicability_decision in ('AUTO', 'MANUAL')),
    constraint ck_compliance_manual_justification check (
        applicability_decision = 'AUTO'
        or applicability_justification is not null
    )
);

create index idx_compliance_results_evaluation
    on compliance_item_results(evaluation_id, item_code_snapshot);

create table compliance_evidence_links (
    id                bigserial primary key,
    item_result_id    bigint not null references compliance_item_results(id) on delete cascade,
    entity_type       varchar(100),
    entity_id         varchar(255),
    uri               varchar(2000),
    description       varchar(1000),
    created_by        varchar(128) not null,
    created_at        timestamp not null default current_timestamp,
    constraint ck_compliance_evidence_locator check (
        uri is not null or (entity_type is not null and entity_id is not null)
    )
);

create index idx_compliance_evidence_result on compliance_evidence_links(item_result_id);
