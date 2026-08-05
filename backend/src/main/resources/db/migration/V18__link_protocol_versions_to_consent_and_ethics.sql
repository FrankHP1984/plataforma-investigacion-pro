alter table consent_document_versions
    add column protocol_version_id bigint references protocol_versions(id);

alter table ethics_review_records
    add column protocol_version_id bigint references protocol_versions(id);

create index idx_consent_document_protocol_version
    on consent_document_versions(protocol_version_id);

create index idx_ethics_review_protocol_version
    on ethics_review_records(protocol_version_id);

comment on column consent_document_versions.protocol_version_id is
    'Frozen protocol version in force at publication. Null only for legacy records whose historical relationship cannot be proven.';

comment on column ethics_review_records.protocol_version_id is
    'Frozen protocol version covered by the external ethics record. Null is retained for legacy evidence and may be used by pending records.';

-- Deliberately no backfill: dates or version order do not prove which protocol document
-- a historical consent publication or external ethics decision actually covered.
