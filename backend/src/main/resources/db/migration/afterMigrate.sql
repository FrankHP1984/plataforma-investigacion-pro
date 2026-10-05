-- Callback de Flyway: se ejecuta al final de cada "migrate", haya o no migraciones pendientes.
--
-- Mantiene activado Row Level Security en TODAS las tablas del esquema "public", incluida
-- flyway_schema_history (ver V21__enable_row_level_security.sql para el porque: Supabase publica
-- ese esquema en su API REST con la clave "anon", que es publica).
--
-- V21 dejo fuera flyway_schema_history y solo cubria las tablas que existian entonces; el
-- linter de Supabase lo marca como "RLS Disabled in Public". Hacerlo aqui en lugar de en una
-- migracion versionada tiene dos ventajas:
--   1. No altera flyway_schema_history desde dentro de una migracion, mientras Flyway la usa
--      para registrar esa misma migracion.
--   2. Es una red de seguridad: si una migracion futura crea una tabla y olvida su
--      "enable row level security", queda cubierta en el mismo arranque.
--
-- Es idempotente (activar RLS donde ya esta activo no hace nada). El backend y Flyway se
-- conectan con el rol dueno de las tablas, que se salta RLS, asi que siguen funcionando igual.

do $$
declare
    t record;
begin
    for t in
        select tablename
        from pg_tables
        where schemaname = 'public'
          and not rowsecurity
    loop
        execute format('alter table public.%I enable row level security', t.tablename);
    end loop;
end $$;
