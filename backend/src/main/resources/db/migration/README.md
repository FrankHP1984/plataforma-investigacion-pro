# Migraciones Flyway

Falta generar `V1__baseline.sql` con el esquema real de las 9 tablas gestionadas por JPA
(`users, experiments, phases, groups, questions, responses, enrollments, participants, invitations`).

## Cómo generarlo

1. Exportar el DDL real desde la Supabase de este proyecto, solo esquema (sin datos):
   ```
   pg_dump --schema-only --no-owner --no-privileges \
     -t users -t experiments -t phases -t groups -t questions \
     -t responses -t enrollments -t participants -t invitations \
     "$DB_URL" > V1__baseline.sql
   ```
   (o exportar el DDL de esas 9 tablas desde el SQL Editor / Database > Schema de Supabase Studio).

2. Revisar el archivo generado: quitar cualquier `CREATE SCHEMA`, `COMMENT ON`, o extensión que
   no sea necesaria, dejando solo `CREATE TABLE` + constraints + índices de esas 9 tablas.

3. No incluir aquí las tablas de `backend/sql/orphan_tables.sql` (organizations, research_teams,
   team_memberships, audit_logs) — siguen siendo ejecución manual hasta que existan entidades
   JPA para ellas.

4. Guardar el resultado como `backend/src/main/resources/db/migration/V1__baseline.sql`
   (mismo directorio que este README).

## Despliegue seguro (evitar downtime por drift no detectado)

`application.properties` ya deja `spring.jpa.hibernate.ddl-auto=none` (no `validate` todavía)
a propósito:

1. Con `V1__baseline.sql` ya colocado, desplegar así primero. Confirmar en logs
   `Flyway ... Successfully baselined schema with version: 1` y arranque limpio.
2. Solo entonces, en un segundo despliegue, cambiar `spring.jpa.hibernate.ddl-auto` a `validate`
   en `application.properties` — a partir de ahí Hibernate solo verifica el esquema contra las
   entidades al arrancar, ya no lo modifica.

Este README puede borrarse una vez `V1__baseline.sql` esté en su sitio.
