-- Tablas de soporte del flujo OAuth del servidor MCP embebido (fusionado desde el proyecto
-- mcp-investigacion). Antes vivian en una base H2 local efimera, que Render borraba en cada
-- redeploy; ahora persisten en esta misma Postgres. No tienen datos de investigacion (esos
-- viven en las tablas del dominio del backend); solo clientes OAuth registrados, codes de
-- autorizacion, tokens opacos emitidos y la cache de claves personales (pit_) por investigador.

create table if not exists investigador_clave (
    supabase_id varchar not null primary key,
    pit_key     varchar not null,
    created_at  timestamp not null
);

create table if not exists oauth_client (
    client_id                  varchar not null primary key,
    redirect_uris              varchar not null,
    token_endpoint_auth_method varchar not null,
    created_at                 timestamp not null
);

create table if not exists oauth_code (
    code                  varchar not null primary key,
    client_id             varchar not null,
    redirect_uri          varchar not null,
    code_challenge        varchar not null,
    code_challenge_method varchar not null,
    supabase_id           varchar not null,
    pit_key               varchar not null,
    expires_at            timestamp not null,
    used                  boolean not null default false
);

create table if not exists oauth_token (
    access_token varchar not null primary key,
    supabase_id  varchar not null,
    pit_key      varchar not null,
    client_id    varchar not null,
    created_at   timestamp not null
);

create index if not exists idx_oauth_code_expires_at on oauth_code(expires_at);
create index if not exists idx_oauth_token_supabase_id on oauth_token(supabase_id);
