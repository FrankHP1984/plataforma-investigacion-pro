-- Semantica explicita de las mediciones y grafo de precedencias entre fases.
-- Las columnas son opcionales para conservar todos los experimentos existentes.

alter table phases add column if not exists measurement_role varchar(40);
alter table phases add column if not exists measurement_key varchar(100);

create table if not exists phase_dependencies (
    phase_id             bigint not null references phases(id) on delete cascade,
    prerequisite_phase_id bigint not null references phases(id) on delete cascade,
    primary key (phase_id, prerequisite_phase_id),
    constraint ck_phase_dependency_not_self check (phase_id <> prerequisite_phase_id)
);

create index if not exists idx_phases_measurement_key on phases(experiment_id, measurement_key);
create index if not exists idx_phase_dependencies_prerequisite on phase_dependencies(prerequisite_phase_id);
