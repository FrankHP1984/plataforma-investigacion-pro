alter table experiments add column protocol_identifier varchar(100);
alter table experiments add column acronym varchar(40);
alter table experiments add column public_title varchar(500);
alter table experiments add column scientific_title varchar(500);
alter table experiments add column brief_summary varchar(5000);

-- Existing display data is useful evidence, but is not silently promoted to a scientific title.
update experiments
set public_title = title,
    brief_summary = description
where public_title is null;

create table consent_document_versions (
    id                  bigserial primary key,
    experiment_id       bigint not null references experiments(id) on delete cascade,
    version_number      integer not null,
    title               varchar(255) not null,
    content             varchar(20000) not null,
    content_sha256      varchar(64) not null,
    status              varchar(20) not null,
    change_reason       varchar(1000),
    requires_reconsent  boolean not null default false,
    created_by          varchar(128) not null,
    created_at          timestamp not null default current_timestamp,
    published_at        timestamp not null default current_timestamp,
    constraint uq_consent_document_version unique (experiment_id, version_number),
    constraint ck_consent_document_version_positive check (version_number > 0),
    constraint ck_consent_document_status check (status in ('CURRENT', 'SUPERSEDED'))
);

create unique index uq_consent_current_per_experiment
    on consent_document_versions(experiment_id)
    where status = 'CURRENT';

create table consent_acceptances (
    id                       bigserial primary key,
    enrollment_id            bigint not null references enrollments(id) on delete cascade,
    consent_version_id       bigint not null references consent_document_versions(id) on delete cascade,
    method                   varchar(40) not null,
    accepted_content_sha256  varchar(64) not null,
    accepted_at              timestamp not null default current_timestamp,
    constraint uq_consent_acceptance_version unique (enrollment_id, consent_version_id),
    constraint ck_consent_acceptance_method check (method in ('PLATFORM_CHECKBOX'))
);

create index idx_consent_acceptance_enrollment
    on consent_acceptances(enrollment_id, accepted_at desc);

-- Preserve legacy consent texts as immutable v1 documents. Historical acceptances are not
-- fabricated: enrolled participants remain without evidence and can be asked to re-consent.
insert into consent_document_versions (
    experiment_id, version_number, title, content, content_sha256, status,
    change_reason, requires_reconsent, created_by, created_at, published_at
)
select e.id,
       1,
       'Consentimiento informado',
       trim(e.consent_text),
       encode(sha256(convert_to(trim(e.consent_text), 'UTF8')), 'hex'),
       'CURRENT',
       'Migración del texto de consentimiento anterior al versionado',
       exists (select 1 from enrollments en where en.experiment_id = e.id),
       'legacy-backfill',
       coalesce(e.created_at, current_timestamp),
       current_timestamp
from experiments e
where e.consent_text is not null and trim(e.consent_text) <> '';
