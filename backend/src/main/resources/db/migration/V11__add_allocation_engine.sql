create table allocation_specifications (
    id                  bigserial primary key,
    experiment_id       bigint not null references experiments(id) on delete cascade,
    version             integer not null,
    algorithm           varchar(40) not null,
    status              varchar(20) not null,
    planned_sample_size integer not null,
    algorithm_version   varchar(80) not null,
    entropy_commitment  varchar(64),
    sequence_digest     varchar(64),
    created_by          varchar(128) not null,
    created_at          timestamp not null default current_timestamp,
    locked_at           timestamp,
    constraint uq_allocation_spec_version unique (experiment_id, version),
    constraint ck_allocation_sample_size check (planned_sample_size between 2 and 100000)
);

create table allocation_arms (
    id               bigserial primary key,
    specification_id bigint not null references allocation_specifications(id) on delete cascade,
    group_id          bigint not null references groups(id) on delete cascade,
    weight            integer not null,
    arm_order         integer not null,
    constraint uq_allocation_arm_group unique (specification_id, group_id),
    constraint uq_allocation_arm_order unique (specification_id, arm_order),
    constraint ck_allocation_arm_weight check (weight between 1 and 100)
);

create table allocation_block_sizes (
    specification_id bigint not null references allocation_specifications(id) on delete cascade,
    size_order       integer not null,
    block_size       integer not null,
    primary key (specification_id, size_order),
    constraint uq_allocation_block_size unique (specification_id, block_size),
    constraint ck_allocation_block_size check (block_size between 2 and 1000)
);

create table allocation_slots (
    id               bigserial primary key,
    specification_id bigint not null references allocation_specifications(id) on delete cascade,
    group_id          bigint not null references groups(id) on delete cascade,
    slot_order        integer not null,
    block_number      integer,
    block_size        integer,
    position_in_block integer,
    status            varchar(20) not null,
    enrollment_id     bigint references enrollments(id) on delete set null,
    consumed_at       timestamp,
    constraint uq_allocation_slot_order unique (specification_id, slot_order),
    constraint uq_allocation_slot_enrollment unique (enrollment_id),
    constraint ck_allocation_block_metadata check (
        (block_number is null and block_size is null and position_in_block is null)
        or (block_number is not null and block_size is not null and position_in_block is not null
            and block_number > 0 and block_size > 0 and position_in_block between 1 and block_size)
    )
);

create index idx_allocation_next_slot
    on allocation_slots(specification_id, status, slot_order);

create table allocation_audit_events (
    id               bigserial primary key,
    specification_id bigint not null references allocation_specifications(id) on delete cascade,
    enrollment_id     bigint references enrollments(id) on delete set null,
    event_type        varchar(50) not null,
    actor             varchar(128) not null,
    details           varchar(1000) not null,
    occurred_at       timestamp not null default current_timestamp
);

create index idx_allocation_audit_specification
    on allocation_audit_events(specification_id, occurred_at);

-- No se hace backfill deliberadamente: los experimentos existentes conservan su comportamiento
-- LEGACY y solo usan el nuevo motor cuando el investigador configura y bloquea un plan.
