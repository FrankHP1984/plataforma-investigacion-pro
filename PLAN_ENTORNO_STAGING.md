# Plan — Entorno de Staging / Pruebas

Estado: en curso. 2026-08-09, revisado el 2026-10-05.

**Actualización 2026-10-05.** Ya está resuelto el bloqueo de la Fase 1 (`V1__baseline.sql`
existe desde `f429926`, y una base de datos vacía migra de V1 a V28 sin errores). Además el
alcance crece con la Fase 7: staging **oculto al público**, **aislado** (sin correos a personas
reales, sin datos reales) y como **único hogar del Banco de Pruebas y del rol TESTER**, que dejan
de existir en producción. La parte de código de la Fase 7 y la ampliación de la CI están hechas;
lo pendiente es la infraestructura (Supabase, Render, correo de pruebas), que requiere las
cuentas del propietario.

---

## 1. Objetivo

Dotar al proyecto de un **entorno de pruebas aislado de producción**, con su propia base de
datos, su propio backend desplegado y su propio frontend desplegado, de forma que:

- Los cambios de la rama `dev-staging` se puedan probar en condiciones reales (base de datos
  en la nube, HTTPS, dominios públicos) **sin tocar los datos ni el servicio que usan los
  investigadores reales**.
- Las migraciones de Flyway se ejerciten primero contra una base de datos desechable antes de
  llegar a producción — hoy `V21` y las siguientes se validan en Testcontainers (`FlywayMigrationIntegrationTest`)
  pero nunca contra una instancia real de Supabase salvo la de producción.
- Exista una URL estable (`*-staging`) para pruebas manuales, para el equipo de banco de pruebas
  (`PLAN_BANCO_DE_PRUEBAS.md`) si en el futuro decide dejar de sembrar datos sintéticos en
  producción, y para revisar un PR grande antes de mergear a `master`.

No sustituye a los tests automáticos (JUnit, Testcontainers, Playwright) ni al análisis de CI:
es la capa siguiente, la que responde a "¿esto funciona de verdad, desplegado, con una base de
datos real?".

---

## 2. Estado actual (lo que ya existe)

| Pieza | Producción hoy | Observación |
|---|---|---|
| Rama | `master` | Protegida implícitamente por ser la única que despliega. `dev-staging` ya existe y sigue el mismo commit. |
| CI | `.github/workflows/ci.yml` | Solo corre en push/PR contra `master`. No cubre `dev-staging`. |
| Backend | Spring Boot, desplegado en **Render** desde `master` (servicio web, `backend/Dockerfile`) | Un único servicio, una única URL pública. |
| Frontend | React + Vite, desplegado en **Render** desde `master` (segundo servicio en la misma cuenta, aparte del backend) | Build de `frontend/` publicando `dist/`. |
| Base de datos | Supabase, proyecto `dfjyrqbesjxnfowtrxwf`, pooler puerto 6543 | Postgres 16, RLS activado desde V21. Migraciones gestionadas por Flyway (`backend/src/main/resources/db/migration`). |
| Auth | Supabase Auth (mismo proyecto que la BD) | Los usuarios de staging no deben mezclarse con los reales. |
| Correo saliente | SMTP no configurado en ningún entorno (`MAIL_HOST`/`MAIL_USERNAME`/`MAIL_PASSWORD` vacíos) | **Ya no es opcional**: la plataforma envía invitaciones a participantes y los códigos de la verificación de entidades. Producción necesita SMTP real; staging, un servicio que capture los correos sin entregarlos (ver Fase 7). |

**Corrección importante sobre este documento:** la versión anterior de este plan asumía, a partir
de `README.md` y `netlify.toml`, que el frontend estaba en Netlify y que había un resto activo de
Railway. **Confirmado por el propietario del proyecto: eso no es así.** Ni Netlify ni Railway están
en uso — todo (backend y frontend) se despliega en **Render**. `netlify.toml` y `.env.railway` son
artefactos muertos en el repo, de una fase anterior del proyecto que nunca llegó a ser el
despliegue real, y se retiran como parte de la Fase 0 de este plan. El `README.md` está desactualizado
en su sección "Despliegue" y se corrige también en la Fase 0.

---

## 3. Arquitectura objetivo

```
                    Rama: dev-staging                    Rama: master
                          |  push/PR                            |  push/PR
                          v                                      v
                CI (GitHub Actions)                    CI (GitHub Actions)
                mismo workflow,                         mismo workflow
                añadir dev-staging
                          |                                      |
                          v                                      v
        Backend STAGING (Render, servicio      Backend PROD (Render, servicio
        web nuevo, auto-deploy dev-staging)     web actual, auto-deploy master)
                          |                                      |
                          v                                      v
        Supabase STAGING (proyecto nuevo,       Supabase PROD (dfjyrqbesjxnfowtrxwf)
        Postgres + Auth propios)

        Frontend STAGING (Render, servicio      Frontend PROD (Render, servicio
        estático nuevo, auto-deploy             estático actual, auto-deploy
        dev-staging)                            master)
```

Todo vive en **Render**: dos servicios por entorno (backend + frontend), cuatro en total entre
staging y producción, todos en la misma cuenta de Render — no hace falta una cuenta separada
salvo que se quiera aislar también la facturación entre entornos (ver §7).

**Regla de oro:** staging y producción no comparten nada — ni proyecto de Supabase, ni servicio
de Render, ni claves. Compartir aunque sea la base de datos anularía el propósito (un `DELETE`
mal probado en staging podría borrar datos reales).

**Local** sigue siendo el tercer entorno, ya documentado en el `README.md`: cada desarrollador
apunta su `application.properties` / `frontend/.env` a su propio proyecto de Supabase (o, si se
prefiere no crear uno por persona, al proyecto de Supabase de staging compartido — ver Fase 1).

---

## 4. Pasos de implementación

### Fase 0 — Limpieza de artefactos muertos y documentación desactualizada

- [ ] Eliminar `netlify.toml` y `.env.railway` del repositorio: no reflejan el despliegue real
      (todo corre en Render) y su sola presencia induce a error — de hecho ya lo hizo, al construir
      la primera versión de este plan sobre esa base equivocada.
- [ ] Corregir la sección "Despliegue" del `README.md` (líneas 347–375 aprox.): sustituir las
      referencias a Railway y Netlify por la descripción real de los dos servicios de Render
      (backend web service + frontend static site), con sus URLs actuales.
- [ ] De paso, revisar si queda alguna otra mención a Railway/Netlify en el repo (comentarios de
      código, otros `.md`) y corregirla o eliminarla en el mismo commit.

### Fase 1 — Base de datos de staging (Supabase)

Esta fase tiene un problema de fondo que hay que resolver **antes** de crear ningún proyecto de
Supabase nuevo, y que además es deuda técnica real de producción, no solo de staging: hoy
`backend/src/main/resources/db/migration/README.md` documenta que **`V1__baseline.sql` no
existe todavía**. Las migraciones `V2` a `V26` asumen que 9 tablas (`users`, `experiments`,
`phases`, `groups`, `questions`, `responses`, `enrollments`, `participants`, `invitations`) ya
existen — en producción existen porque las creó Hibernate con `ddl-auto=update` antes de que el
proyecto adoptase Flyway, no por ninguna migración. `spring.flyway.baseline-on-migrate=true` con
`baseline-version=1` funciona hoy en producción por eso: al no haber fichero `V1`, Flyway
simplemente marca la versión 1 como "ya aplicada" sin ejecutar nada, y continúa desde `V2`. Contra
un proyecto de Supabase nuevo y vacío, esas 9 tablas no existen en ningún sitio: `V2` intentaría
alterar tablas que no están, y el arranque fallaría.

**El plan profesional para esto no es un parche por entorno — es cerrar el hueco de una vez,
de forma que el mismo `application.properties` sirva para producción y para staging sin
configuración especial.** El comportamiento de `baseline-on-migrate` de Flyway ya está pensado
para esto: solo actúa (baseliniza y salta) cuando el esquema destino **no está vacío**; contra un
esquema vacío, con `V1__baseline.sql` en su sitio, Flyway simplemente ejecuta todas las
migraciones en orden desde `V1`, exactamente como cualquier arranque limpio. Los pasos:

- [x] **1.1 — Generar `V1__baseline.sql`** (hecho en `f429926`, 2026-08-09) siguiendo el procedimiento que ya deja escrito
      `backend/src/main/resources/db/migration/README.md`: `pg_dump --schema-only` de las 9 tablas
      contra la Supabase de **producción**, limpiar el resultado (sin `CREATE SCHEMA`/`COMMENT ON`/
      extensiones sobrantes, solo `CREATE TABLE` + constraints + índices) y guardarlo en
      `backend/src/main/resources/db/migration/V1__baseline.sql`.
- [x] **1.2 — Verificar `V1` en aislamiento antes de acercarlo a nada real.** (2026-10-05: un
      Postgres 16 vacío migra de V1 a V28 sin errores.) El proyecto ya tiene
      la herramienta adecuada para esto: `FlywayMigrationIntegrationTest` (Testcontainers +
      Postgres 16) hoy *sintetiza* esas 9 tablas desde las entidades JPA para poder ejercitar
      `V2..V26`. Con `V1__baseline.sql` ya escrito, cambiar ese test para que en su lugar aplique
      **el propio `V1` real**, seguido de `V2..V26`, y termine igual con
      `hbm2ddl.auto=validate` contra las entidades. Si el test pasa, `V1` es fiel al esquema que
      Hibernate llevaba manteniendo — es la misma verificación rigurosa que ya se le exigió a la
      migración V21 de RLS antes de tocar producción.
- [ ] **1.3 — Desplegar `V1` contra producción primero, no contra staging.** (`V1` ya está en
      `master`; falta confirmar en `flyway_schema_history` de producción que la versión 1 figura
      como *baseline* y no como ejecutada.) Con el test en verde,
      el siguiente deploy de producción debe mostrar en logs `Flyway ... Successfully baselined
      schema with version: 1` (baseliniza, no ejecuta, porque el esquema de producción ya tiene
      esas tablas) y arrancar limpio. Esto es exactamente el "despliegue seguro" que ya describe el
      propio `README.md` de migraciones — y de paso cierra esa deuda documentada, con o sin
      staging de por medio.
- [ ] **1.4 — Crear el proyecto de Supabase de staging** (p. ej. `epistelaris-staging`), misma
      región que producción. Guardar sus credenciales (`SUPABASE_URL`, `SUPABASE_ANON_KEY`,
      `SUPABASE_JWT_SECRET`, cadena de conexión Postgres) en un gestor de secretos — nunca en el
      repo ni en un `.env` versionado.
- [ ] **1.5 — Arrancar el backend de staging contra el proyecto vacío, sin tocar
      `application.properties`.** Con `V1__baseline.sql` ya en el classpath, Flyway detecta el
      esquema vacío y aplica `V1..V26` completas en orden normal (no baseliniza, porque
      baseline-on-migrate no actúa sobre esquemas vacíos). Confirmar en logs que dice
      `Migrating schema "public" to version "1"` (no "baselined") y que el arranque termina sin
      errores de Hikari/Flyway.
- [ ] **1.6 — Ejecutar `backend/sql/orphan_tables.sql` manualmente contra staging**, en el SQL
      Editor de Supabase, tal y como ya indica su cabecera para producción. Cubre las tablas que no
      tienen entidad JPA (`organizations`, `research_teams`, `team_memberships`, `audit_logs`) y las
      columnas añadidas a `experiments`/`users`. El script usa `if not exists` — es idempotente,
      seguro de repetir.
- [ ] **1.7 — Verificar RLS activo** en las tablas de staging con el Table Editor de Supabase
      (debería quedar cubierto automáticamente porque `V21` es parte del `V1..V26` que ya corrió).
- [ ] **1.8 — Activar Supabase Auth** en el proyecto de staging con la misma configuración de
      proveedores (magic link / OAuth) que producción.
- [ ] **1.9 — Decidir la política de datos de staging**: ¿vacío y se puebla con el banco de
      pruebas (`PLAN_BANCO_DE_PRUEBAS.md`) cada vez que se necesite, o se mantiene un dataset fijo
      de referencia? Recomendado: vacío + banco de pruebas, porque ya existe la infraestructura de
      siembra y evita mantener un segundo mecanismo de datos de ejemplo.

### Fase 2 — Backend de staging (Render)

- [ ] Crear un **segundo servicio en Render** (mismo proyecto/cuenta de Render sirve; no hace
      falta una cuenta distinta salvo que se quiera aislar también la facturación) apuntando al
      repositorio, rama `dev-staging`, con auto-deploy activado en cada push a esa rama.
- [ ] Variables de entorno del servicio de staging (mismas claves que produción, valores del
      proyecto de Supabase de staging):
      `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `SUPABASE_URL`, `SUPABASE_ANON_KEY`,
      `SUPABASE_JWT_SECRET`, `CORS_ALLOWED_ORIGINS` (apuntando al dominio del frontend de
      staging, no al de producción ni a `localhost`), `MCP_PUBLIC_BASE_URL` (URL pública del
      backend de staging).
- [ ] Confirmar el plan de Render usado (free/hobby duerme el servicio tras inactividad — aceptable
      para staging, a diferencia de producción).
- [ ] Anotar la URL pública resultante (algo como `epistelaris-backend-staging.onrender.com`).

### Fase 3 — Frontend de staging (Render, Static Site)

- [ ] Crear un **segundo servicio Static Site en Render** (mismo tipo que el frontend de
      producción), apuntando al repositorio, rama `dev-staging`, con auto-deploy en cada push a
      esa rama. Build command y publish directory iguales a los de producción (`npm run build` /
      `frontend/dist`).
- [ ] Variables de entorno de build específicas de este servicio (Vite las incrusta en el bundle
      en tiempo de build, así que deben quedar fijadas en la configuración del servicio de Render,
      no compartidas con el de producción):
      `VITE_SUPABASE_URL`, `VITE_SUPABASE_ANON_KEY` — valores del proyecto de Supabase de
      staging (Fase 1).
- [ ] Configurar el enrutado hacia el backend de staging (proxy/rewrite de `/api/*` o llamada
      directa desde el frontend a la URL pública del backend de staging vía variable de entorno,
      según cómo esté resuelto ese enrutado en el servicio de producción — replicar el mismo
      mecanismo, solo que apuntando a la URL del backend de staging en vez de al de producción).
- [ ] Configurar `cors.allowed-origins` en el backend de staging (Fase 2) con la URL pública que
      Render asigne a este Static Site.
- [ ] Anotar la URL pública resultante (algo como `epistelaris-frontend-staging.onrender.com`).

### Fase 4 — CI/CD

- [x] (2026-10-05) La CI corre en `master` y `dev-staging`, y tiene un segundo trabajo para el
      frontend (lint, tests y build), que antes no se probaba en CI.
- [x] Ampliar `.github/workflows/ci.yml` para que el job de build/test corra también en
      `push`/`pull_request` contra `dev-staging`, no solo `master`.
- [ ] Evaluar si conviene un segundo workflow (`deploy-staging.yml`) que, tras un CI verde en
      `dev-staging`, dispare el deploy — en la práctica esto ya lo hace Render por auto-deploy en
      push, así que probablemente no hace falta un workflow adicional salvo que se quiera
      bloquear el deploy hasta que CI pase (recomendado: en Render, no habilitar auto-deploy
      directo del push, sino "deploy on successful CI check" si el plan lo permite; si no,
      aceptar que el deploy y el CI corren en paralelo y basta con no promocionar a `master` si
      CI falla).
- [ ] Documentar en `README.md` la existencia del entorno de staging y sus URLs, igual que ya
      documenta producción en la sección "Despliegue".

### Fase 5 — Flujo de trabajo Git

- [ ] **Requiere GitHub Pro (o un plan de equipo).** Comprobado el 2026-10-05: en un repositorio
      privado del plan gratuito, la API de protección de ramas responde 403. Sin ello, la regla
      "nada llega a `master` sin pasar por `dev-staging`" depende de la disciplina del equipo.
- [ ] Proteger `master` en GitHub (Settings → Branches): requerir PR, requerir que el check de
      CI pase, prohibir push directo. Hoy no hay protección visible y cualquier push directo a
      `master` despliega a producción sin pasar por `dev-staging`.
- [ ] Flujo recomendado: rama de feature → PR contra `dev-staging` → revisión + CI →
      merge a `dev-staging` → deploy automático a staging → verificación manual/e2e en staging →
      PR de `dev-staging` a `master` → merge → deploy a producción.
- [ ] Decidir si `dev-staging` también exige PR (recomendado que sí, aunque con revisión más
      ligera que `master`) o si se permite push directo por ser el entorno de pruebas.

### Fase 6 — Pruebas contra staging

- [ ] Apuntar la configuración de Playwright (`frontend/playwright.config.js`,
      `frontend/e2e/`) a la URL de staging como `baseURL` alternativo, seleccionable por variable
      de entorno, para poder correr la suite E2E completa contra el entorno real desplegado y no
      solo en local.
- [ ] Si en el futuro el banco de pruebas (`PLAN_BANCO_DE_PRUEBAS.md`) se traslada de producción
      a staging, actualizar la tabla de "Decisiones ya tomadas" de ese documento y el servidor MCP
      `testing` para apuntar al backend de staging en vez de al de producción.

---

### Fase 7 — Staging oculto, aislado y hogar del Banco de Pruebas

Lo que se suele exigir a un staging profesional, y cómo se cubre aquí:

**Entorno declarado (hecho en código, 2026-10-05).** `APP_ENVIRONMENT` en el backend y
`VITE_APP_ENVIRONMENT` en el frontend valen `production`, `staging` o `local`. Si faltan se asume
`production`, de modo que olvidar configurarlas apaga las herramientas de pruebas en vez de
encenderlas. Un valor desconocido impide arrancar el backend.

- [x] Fuera de producción, el backend añade `X-Robots-Tag: noindex, nofollow` a todas sus
      respuestas, y la compilación del frontend añade `<meta name="robots" content="noindex">`,
      sustituye `robots.txt` por uno que lo prohíbe todo y elimina `sitemap.xml`.
- [x] Aviso fijo "STAGING · entorno de pruebas" en la interfaz cuando no es producción.
- [x] En producción no existe el Banco de Pruebas: las herramientas MCP de escenarios no se
      registran, el goteo programado no actúa aunque se active `testing.drip.enabled`, la siembra
      (`seed-banco-pruebas`) se niega a correr y el panel de administración no permite asignar el
      rol TESTER (y el backend lo rechaza).

**Pendiente (infraestructura, cuentas del propietario):**

- [ ] **Registro cerrado** en el proyecto de Supabase de staging (Authentication → desactivar
      las altas públicas). Las cuentas se crean por invitación o con un script. Es la capa que
      más protege: aunque alguien encuentre la URL, no puede crear una cuenta.
- [ ] **Correo en caja de arena**: en staging, `MAIL_HOST`/`MAIL_USERNAME`/`MAIL_PASSWORD`
      apuntan a un servicio que captura los mensajes sin entregarlos (p. ej. Mailtrap, el
      equivalente en la nube del Mailpit que usa la receta local). Staging nunca debe escribir a
      personas reales.
- [ ] **Solo datos sintéticos**: staging se puebla con el Banco de Pruebas. No se copian datos de
      producción (son datos personales de participantes).
- [ ] **Cuentas para las pruebas automáticas**: un ADMIN (`ADMIN_EMAILS` del backend de staging),
      cuentas de investigador, de participante y TESTER creadas para la suite E2E, con sus
      credenciales en los secretos de la CI.
- [ ] **Limpieza de producción**, una vez staging funcione: revisar las cuentas TESTER y los
      experimentos sintéticos (`users.is_synthetic`, `test_scenarios`) que existan en producción
      y decidir qué se conserva. Borrar es irreversible: hacerlo con copia de seguridad y por
      separado.
- [ ] Opcional, la capa más estricta: un subdominio (`staging.epistelaris.com`) detrás de una
      puerta de acceso tipo Cloudflare Access, que pide identificarse antes de cargar nada.

---

## 5. Gestión de secretos

Ningún valor de esta lista debe vivir en el repositorio (ni siquiera en un commit antiguo):

| Secreto | Dónde vive hoy | Dónde debe vivir para staging |
|---|---|---|
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` staging | No existe aún | Variables de entorno del servicio web de Render (backend de staging) |
| `SUPABASE_URL` / `SUPABASE_ANON_KEY` / `SUPABASE_JWT_SECRET` staging | No existe aún | Render, servicio del backend de staging |
| `VITE_SUPABASE_URL` / `VITE_SUPABASE_ANON_KEY` staging | No existe aún | Render, servicio Static Site del frontend de staging (variables de build) |
| `MCP_PUBLIC_BASE_URL` staging | No existe aún | Render (backend de staging) |
| `CORS_ALLOWED_ORIGINS` staging | No existe aún | Render (backend de staging) — URL del Static Site de staging |
| `APP_ENVIRONMENT=staging` / `VITE_APP_ENVIRONMENT=staging` | No existe aún | Render: backend de staging / Static Site de staging. En producción, `production` (o sin definir). |
| `ADMIN_EMAILS` | Producción: pendiente de configurar | Render, backend de cada entorno (primer ADMIN) |
| `MAIL_HOST` / `MAIL_USERNAME` / `MAIL_PASSWORD` staging | No existe aún | Render (backend de staging) — credenciales del servicio de correo de pruebas |

Si en algún momento se necesita compartir estas credenciales entre personas del equipo, usar un
gestor de secretos (1Password, Bitwarden, o el propio panel de variables de entorno de Render con
acceso por rol) — no un mensaje de chat ni un fichero suelto.

---

## 6. Checklist resumido (orden de ejecución)

1. [ ] Fase 0 — eliminar `netlify.toml`/`.env.railway` y corregir el `README.md`.
2. [~] Fase 1.1–1.3 (1.1 y 1.2 hechas; falta confirmar 1.3 en producción) — generar `V1__baseline.sql`, verificarlo con `FlywayMigrationIntegrationTest`
       y desplegarlo primero contra **producción** (esto es deuda técnica real, no solo un
       requisito de staging).
3. [ ] Fase 1.4–1.9 — crear el proyecto Supabase de staging y dejarlo listo (esquema completo,
       tablas huérfanas, RLS, Auth).
4. [ ] Fase 2 — crear el servicio web de Render de staging (backend) apuntando a `dev-staging`.
5. [ ] Fase 3 — crear el Static Site de Render de staging (frontend) apuntando a `dev-staging`.
6. [ ] Fase 4 — ampliar CI a `dev-staging`.
7. [ ] Fase 5 — proteger `master`, formalizar el flujo PR feature → dev-staging → master.
8. [ ] Fase 6 — apuntar E2E a staging.
9. [ ] Fase 7 — registro cerrado, correo en caja de arena, cuentas de prueba y limpieza de
       producción (la parte de código ya está hecha).
10. [ ] Actualizar `README.md` con las URLs y el flujo nuevo una vez todo esté verificado en vivo.

---

## 7. Fuera de alcance de este plan

- No cubre facturación ni límites de plan de Render/Supabase (usar los planes gratuitos mientras
  el volumen de pruebas lo permita; revisar si se acerca a los límites).
- No cubre un tercer entorno adicional (p. ej. "QA" separado de "staging"): con local +
  dev-staging + master se considera suficiente para el tamaño actual del proyecto.
- El traslado del Banco de Pruebas a staging ya está decidido (Fase 7).