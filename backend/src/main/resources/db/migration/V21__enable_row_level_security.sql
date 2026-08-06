-- Cierra el acceso anonimo a los datos a traves de la API REST automatica de Supabase.
--
-- El problema que resuelve:
--
-- La base de datos vive en un proyecto de Supabase, y Supabase publica automaticamente una API
-- REST (PostgREST) sobre el esquema "public": cada tabla queda accesible en
-- https://<proyecto>.supabase.co/rest/v1/<tabla>. Esa API se abre con la clave "anon", que por
-- diseno es publica -- viaja dentro del bundle de JavaScript que descarga cualquier visitante.
--
-- El modelo de seguridad de Supabase da por hecho que esa puerta la cierra Row Level Security
-- dentro de Postgres. Pero RLS solo se activa solo cuando la tabla se crea desde el panel de
-- Supabase; las que se crean con SQL desde fuera -- que son todas las nuestras, porque las crea
-- Flyway -- nacen SIN RLS. Resultado: el control de acceso que implementa el backend
-- (OwnershipChecker, roles PI/colaborador/visor) no protege esa segunda puerta, porque esa via
-- ni siquiera pasa por Java.
--
-- Al activar RLS sin definir ninguna politica, la regla por defecto de Postgres es denegar todo,
-- asi que la API publica deja de devolver filas.
--
-- Por que esto NO rompe la aplicacion:
--
--   1. El backend se conecta con el rol "postgres", que es el dueno de estas tablas, y en
--      PostgreSQL el dueno de una tabla se salta RLS. Sigue leyendo y escribiendo igual.
--   2. El frontend solo usa Supabase para autenticacion (supabase.auth, esquema "auth"): no hay
--      ni una sola llamada a supabase.from(...), todos los datos los pide al backend.
--
-- Deliberadamente NO se usa "force row level security": eso aplicaria las reglas tambien al
-- dueno de la tabla y dejaria al backend sin acceso.
--
-- Se recorren las tablas en lugar de enumerarlas porque las mas sensibles (users, responses,
-- participants, experiments...) no aparecen en ningun fichero de migracion: son anteriores a la
-- adopcion de Flyway, las creo Hibernate con ddl-auto y quedaron cubiertas por baseline-version=1.
-- Listarlas a mano habria dejado fuera justo las que guardan datos personales.
--
-- Nota para el futuro: esto cubre las tablas existentes hoy. Cada tabla nueva vuelve a nacer sin
-- RLS, asi que conviene anadir su "enable row level security" en la migracion que la cree.

do $$
declare
    t record;
begin
    for t in
        select tablename
        from pg_tables
        where schemaname = 'public'
          -- La tabla de control de Flyway se deja al margen: es fontaneria de la herramienta,
          -- no datos de la aplicacion.
          and tablename <> 'flyway_schema_history'
    loop
        -- Repetirlo sobre una tabla que ya tiene RLS activado no da error, asi que la migracion
        -- es segura aunque alguna se haya activado antes a mano desde el panel de Supabase.
        execute format('alter table public.%I enable row level security', t.tablename);
    end loop;
end $$;
