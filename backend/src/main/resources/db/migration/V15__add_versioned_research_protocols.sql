create table research_protocols (
    id              bigserial primary key,
    experiment_id   bigint not null references experiments(id) on delete cascade,
    created_by      varchar(128) not null,
    created_at      timestamp not null default current_timestamp,
    constraint uq_research_protocol_experiment unique (experiment_id)
);

create table protocol_versions (
    id                  bigserial primary key,
    protocol_id         bigint not null references research_protocols(id) on delete cascade,
    version_number      integer not null,
    base_version_id     bigint references protocol_versions(id),
    status              varchar(20) not null,
    title               varchar(500) not null,
    summary             varchar(5000),
    structured_content  text,
    amendment_reason    varchar(2000),
    created_by          varchar(128) not null,
    created_at          timestamp not null default current_timestamp,
    updated_at          timestamp not null default current_timestamp,
    frozen_by           varchar(128),
    frozen_at           timestamp,
    constraint uq_protocol_version_number unique (protocol_id, version_number),
    constraint ck_protocol_version_positive check (version_number > 0),
    constraint ck_protocol_version_status check (status in ('DRAFT', 'FROZEN', 'SUPERSEDED')),
    constraint ck_protocol_version_base check (
        (version_number = 1 and base_version_id is null and amendment_reason is null)
        or (version_number > 1 and base_version_id is not null and amendment_reason is not null)
    ),
    constraint ck_protocol_version_frozen_metadata check (
        (status = 'DRAFT' and frozen_by is null and frozen_at is null)
        or (status in ('FROZEN', 'SUPERSEDED') and frozen_by is not null and frozen_at is not null)
    )
);

create unique index uq_protocol_single_draft
    on protocol_versions(protocol_id)
    where status = 'DRAFT';

create unique index uq_protocol_single_frozen
    on protocol_versions(protocol_id)
    where status = 'FROZEN';

create index idx_protocol_versions_history
    on protocol_versions(protocol_id, version_number desc);
