-- SOLO PARA STAGING. No es una migracion de Flyway a proposito: en produccion el registro es
-- libre y este script no debe aplicarse nunca alli.
--
-- Limita quien puede crear una cuenta en el Supabase de staging. Supabase llama a la funcion
-- antes de crear cada usuario (hook "Before User Created"), sea por el formulario de registro,
-- por un proveedor externo o desde la API de administracion. Solo prosperan las direcciones de
-- la lista; al resto se le responde que el registro esta cerrado.
--
-- Cada entrada de la lista es un correo exacto (ana@ejemplo.com) o un dominio con @ delante
-- (@pruebas.ejemplo.com, que incluye sus subdominios): el mismo formato que
-- MAIL_ALLOWED_RECIPIENTS en el backend.
--
-- Aplicar (idempotente):
--   supabase db query --linked -f backend/sql/staging/restrict_signups.sql
-- Activar despues, una sola vez, en el panel de Supabase de staging:
--   Authentication -> Hooks -> Before User Created -> Postgres -> public.hook_staging_restrict_signup
-- Gestionar la lista:
--   insert into public.staging_signup_allowlist (entry, note) values ('@pruebas.ejemplo.com', 'Sistema de pruebas');

create table if not exists public.staging_signup_allowlist (
    entry      text primary key check (entry = lower(entry) and entry like '%@%'),
    note       text,
    created_at timestamptz not null default now()
);

-- Nadie la lee ni la escribe por la API publica de Supabase: solo el servicio de autenticacion.
alter table public.staging_signup_allowlist enable row level security;
revoke all on table public.staging_signup_allowlist from anon, authenticated, public;
grant select on table public.staging_signup_allowlist to supabase_auth_admin;

drop policy if exists "auth lee la lista de registro" on public.staging_signup_allowlist;
create policy "auth lee la lista de registro" on public.staging_signup_allowlist
    as permissive for select to supabase_auth_admin using (true);

create or replace function public.hook_staging_restrict_signup(event jsonb)
returns jsonb
language plpgsql
stable
as $$
declare
    email  text := lower(trim(coalesce(event->'user'->>'email', '')));
    domain text := split_part(email, '@', 2);
begin
    if email <> '' and exists (
        select 1
        from public.staging_signup_allowlist l
        where l.entry = email
           or (left(l.entry, 1) = '@'
               and (domain = substr(l.entry, 2) or domain like '%.' || substr(l.entry, 2)))
    ) then
        return '{}'::jsonb;
    end if;

    return jsonb_build_object('error', jsonb_build_object(
        'http_code', 403,
        'message', 'El registro está cerrado en este entorno.'));
end;
$$;

grant execute on function public.hook_staging_restrict_signup(jsonb) to supabase_auth_admin;
revoke execute on function public.hook_staging_restrict_signup(jsonb) from authenticated, anon, public;
