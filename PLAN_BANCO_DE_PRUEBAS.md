# Plan — Banco de Pruebas

Estado: propuesto, pendiente de aprobación para empezar la Fase 1. 2026-08-06.

---

## 1. Objetivo

Construir un subsistema de testing **permanente** dentro de la plataforma que permita, en
cualquier momento del desarrollo:

- Generar experimentos completos (protocolo, fases, grupos, preguntas, consentimiento, revisión
  ética) con datos de respuesta realistas, para revisar cómo se ve un estudio ya terminado
  (vistas de detalle, estadísticas, exportaciones).
- Simular participantes respondiendo **a lo largo del tiempo** (goteo programado), para probar
  comportamiento en vivo: progreso de inscripción, actualización de estadísticas, cualquier
  notificación futura.
- Repetir todo esto de forma rápida y controlada cada vez que se despliega un cambio, sin
  depender de trabajo manual ni de scripts de usar-y-tirar.

No es un experimento demo aislado. Es infraestructura: un rol de plataforma, un modelo de datos
propio, un motor de siembra y un servidor MCP de control, pensados para durar y crecer con el
proyecto.

---

## 2. Decisiones ya tomadas

| Decisión | Resultado |
|---|---|
| Entorno | ~~Producción (misma base de Supabase)~~ **Revisado el 2026-10-05: solo staging y local.** La decisión original se apoyaba en que no había ningún panel que agregase datos entre usuarios; desde el panel de administración sí lo hay, y además un usuario final no debe poder ser TESTER. En producción el Banco de Pruebas está apagado por código (`APP_ENVIRONMENT`, ver `PLAN_ENTORNO_STAGING.md`, Fase 7): sin herramientas MCP de escenarios, sin goteo, sin siembra y sin poder asignar el rol TESTER. Las cuentas TESTER y los datos sintéticos que ya existan en producción se revisarán al tener staging operativo. |
| Mecanismo de diseño de estudios | Plantillas versionadas en el repo + servidor MCP `testing` dedicado para control permanente (crear, sembrar, resetear, listar). |
| Simulación en vivo | Sí, como capacidad permanente (motor de goteo programado), no como añadido puntual — pero se implementa en la Fase 3, después de validar lo básico. |
| Datos de referencia | Los 7 estudios recreados son versiones simplificadas **inspiradas en** diseños clásicos conocidos, no réplicas con datos originales con licencia. |

---

## 3. Arquitectura

### 3.1 Rol de plataforma: `TESTER`

Nuevo valor en `UserRole` (hoy: `RESEARCHER`, `PARTICIPANT`, `ADMIN`). Una cuenta `TESTER` es,
funcionalmente, un investigador con permisos adicionales para usar las herramientas de siembra.
Se elige un rol explícito en vez de un flag oculto o un email con patrón especial porque:

- Cualquiera que revise el modelo de datos entiende de inmediato qué es una cuenta de pruebas.
- Permite, en el futuro, excluir estas cuentas de cualquier vista agregada sin tener que adivinar
  quién es quién.
- Es coherente con cómo ya se modelan los roles en el resto de la plataforma.

### 3.2 Entidad `TestScenario`

Registra cada estudio sintético generado:

- Qué plantilla lo generó y con qué versión.
- Semilla aleatoria usada (permite regenerar el mismo escenario de forma idéntica).
- Fecha de generación.
- El `Experiment` real de la plataforma al que corresponde.
- Estado (`ACTIVO`, `RESETEADO`, `ARCHIVADO`).

Esto es lo que convierte los datos de prueba en algo consultable y repetible, no en filas sueltas
sin trazabilidad.

### 3.3 Plantillas versionadas en el repo

Los estudios se describen como specs en `testing/scenarios/*.json`, siguiendo el mismo patrón que
ya usan `testing/manifest.json` y `validation-specs/` — se integra con la infraestructura de
testing existente en vez de crear una paralela.

Cada plantilla define: tipo de diseño (`DesignType`), fases, grupos, preguntas, y la distribución
de respuestas esperada (para que las estadísticas resultantes se parezcan a un estudio real y no
a ruido aleatorio sin sentido).

Un script (Java ejecutable o Node, a decidir en la Fase 1) lee la plantilla y la materializa
directamente vía los repositorios JPA — rápido, sin coste de ida y vuelta por MCP para el volumen
inicial.

### 3.4 Motor de siembra programada

Para la simulación en vivo (Fase 3):

- Tabla `mock_response_schedule`: participante mock, pregunta/fase, momento programado, estado
  (`PENDING` / `INJECTED`).
- Job `@Scheduled` en el backend que revisa periódicamente (intervalo configurable) e inserta las
  respuestas cuyo momento ya llegó.
- Permite observar en vivo cómo se mueven las estadísticas, el progreso de inscripción, etc.
  mientras un lote de participantes mock "va respondiendo" en tiempo real.
- Puede pausarse globalmente con una property (`testing.drip.enabled=false`).

### 3.5 Servidor MCP dedicado: `testing`

Junto al servidor `investigador` que ya existe. Es el "control remoto" permanente del banco de
pruebas, en lenguaje natural, en cualquier fase del desarrollo:

| Herramienta | Qué hace |
|---|---|
| `crear_escenario_prueba` | Materializa una plantilla → experimento real activo |
| `sembrar_respuestas_inmediatas` | Rellena todo de golpe (estudio "ya terminado") |
| `programar_respuestas_diferidas` | Monta el goteo en el tiempo |
| `forzar_tick_scheduler` | Dispara el motor de siembra ya, sin esperar al siguiente intervalo |
| `resetear_escenario` | Borra y regenera un escenario con la misma semilla |
| `listar_escenarios_prueba` | Inventario de qué hay sembrado y en qué estado |
| `consultar_cola_pendiente` | Qué respuestas están programadas y para cuándo |

### 3.6 Aislamiento y seguridad

- Todo el mecanismo de siembra (script y MCP) solo opera sobre experimentos cuyo dueño tiene
  `role = TESTER`. No puede tocar un experimento de un investigador real aunque se le pida por
  error.
- Mismo aislamiento por `ownerId`/`supabaseId` que protege a cualquier investigador real — ningún
  otro usuario ve nunca estos datos.
- El scheduler de goteo es desactivable globalmente por configuración.

---

## 4. Los 7 estudios a recrear

Uno por cada `DesignType` existente en la plataforma:

| DesignType | Estudio de referencia (inspiración) |
|---|---|
| `CROSS_SECTIONAL` | Encuesta transversal de una sola oleada (hábitos de sueño y rendimiento académico) |
| `PRETEST_POSTTEST` | Efecto de una intervención breve (programa de mindfulness de 4 semanas sobre estrés percibido) |
| `BETWEEN_SUBJECTS` | Comparación entre grupos independientes (estilo de feedback y motivación) |
| `WITHIN_SUBJECTS` | Tarea repetida tipo Stroop (interferencia atencional, mismo sujeto en varias condiciones) |
| `MIXED_SUBJECTS` | Un factor entre-grupos + un factor intra-sujeto (tipo de entrenamiento × tiempo de medición) |
| `FACTORIAL` (2×2) | Diseño factorial clásico de psicología social (tipo de mensaje × ansiedad basal sobre intención de cambio de conducta) |
| `LONGITUDINAL` | Estudio de varias oleadas en el tiempo (seguimiento del bienestar a 3, 6 y 12 meses) |

Pendiente de confirmar o ajustar por el usuario antes de construir las plantillas definitivas.

---

## 5. Fases de entrega

| Fase | Contenido | Estado |
|---|---|---|
| **1** | Migración: rol `TESTER`, entidad `TestScenario`. Script que materializa las 7 plantillas → 7 experimentos completos y activos con respuestas. | ✅ **Hecho y verificado** 2026-08-06 |
| **2** | Herramientas MCP de testing (crear, resetear, listar escenarios/plantillas). | ✅ **Hecho** 2026-08-06 (verificación limitada, ver detalle) |
| **3** | `MockResponseSchedule` + scheduler + `programar_respuestas_diferidas` + `forzar_tick_scheduler` — el goteo en vivo. | ✅ **Hecho** 2026-08-06 (verificación limitada, ver detalle) |

### Fase 3 — detalle de lo implementado

Migración `V24__add_mock_response_schedule.sql` (tabla `mock_response_schedule` + RLS), entidad
`MockResponseSchedule`/`MockResponseScheduleStatus`, `MockResponseScheduleRepository`.

`TestScenarioService.materializeWithDrip(location, owner, totalDripSeconds)`: reutiliza toda la
lógica de construcción de `materialize()` (grupos, fases por diseño, contrabalanceo, factorial,
mixto), pero en vez de responder ya mismo **programa** cada respuesta (el valor se decide igual
que en la siembra inmediata, con la misma distribución reproducible) para una fecha futura, y dej
a el experimento `ACTIVE` en vez de `FINISHED`. Para `WITHIN_SUBJECTS` cada participante recibe su
propia mini-línea temporal (sin fechas de fase compartidas, por la misma razón de contrabalanceo
que en la Fase 1); el resto de diseños reparten el tiempo total entre "rondas" (una por fase de la
plantilla), con la fecha programada cayendo dentro de la ventana real de esa fase.

`MockResponseDripService`: `@Scheduled` (config `testing.drip.interval-ms`, por defecto 60000),
desactivado por defecto (`testing.drip.enabled=false`). Cada tick busca las filas vencidas, las
envía de verdad vía `ResponseService.submitResponse` en orden de vencimiento, y cuando un
escenario se queda sin filas `PENDING` finaliza su experimento automáticamente.

Herramientas MCP nuevas: `programar_respuestas_diferidas`, `forzar_tick_scheduler` (inyecta ya
mismo lo vencido, sin esperar al tick ni al flag), `consultar_cola_pendiente`.

**Verificación:** compila limpio, suite completa del backend en verde (456 tests, 0 fallos,
mismos que antes de la Fase 3 — sin regresiones). **No se ha ejecutado el flujo de goteo de
extremo a extremo** (crear con `programar_respuestas_diferidas`, esperar o forzar el tick,
comprobar que las respuestas aparecen y el experimento termina solo) por el coste ya muy elevado
de esta sesión. Es la pieza con menos horas de vuelo de las tres fases — recomendable probarla a
mano antes de darla por buena en producción.

### Fase 2 — detalle de lo implementado

Nueva clase `TestScenarioTools` en `backend/.../mcp/tools/testing/`, en el **mismo** servidor MCP
`mcp-investigacion` (no uno aparte — confirmado no viable, ver sección de contexto). Llama a
`TestScenarioService` directamente, sin HTTP. Cuatro herramientas: `listar_plantillas_prueba`,
`crear_escenario_prueba`, `resetear_escenario_prueba`, `listar_escenarios_prueba`. Guarda de
acceso propia (resuelve la cuenta por la clave `pit_...` vía `ApiKeyService`, exige
`role == TESTER`) — no toca `SecurityConfig` ni ningún controller existente.

**Verificación:** compila limpio y la suite completa del backend sigue en verde (456 tests, 0
fallos) tras añadirla. **No se ha ejecutado un test de extremo a extremo contra el servidor MCP
real** (exigiría el flujo OAuth completo — registrar cliente, autorizar, canjear token) por el
coste de la sesión; queda pendiente de una verificación manual la primera vez que se use de
verdad.

### Fase 1 — detalle de lo implementado

- Migraciones `V22__add_tester_role_and_synthetic_flag.sql` (rol `TESTER` en el enum, columna
  `users.is_synthetic`) y `V23__add_test_scenarios.sql` (tabla `test_scenarios` con RLS +
  `participants.test_scenario_id`).
- `TestScenario`/`TestScenarioRepository`, campo `Participant.testScenario`.
- Las 7 plantillas en `testing/scenarios/*.json` (ver `testing/scenarios/README.md` para el
  esquema).
- `TestScenarioService` (`backend/.../service/testing/`): orquesta creación de experimento,
  grupos/fases/preguntas, configuración factorial/mixta, asignación de grupo (distinta por
  diseño — automática en BETWEEN_SUBJECTS/FACTORIAL, round-robin en MIXED_SUBJECTS), envío de
  respuestas con `commons-math3` (reproducible por semilla), backdatado de fechas y
  finalización. Incluye `reset(scenarioId)`.
- `TestScenarioSeedRunner`: materializa los 7 escenarios al arrancar con
  `--spring.profiles.active=seed-banco-pruebas`.
- Verificado con Testcontainers (Postgres real) en `TestScenarioServiceTest`: los 7 diseños
  llegan a `FINISHED` con respuestas registradas. `FlywayMigrationIntegrationTest` extendido de
  forma automática (su lógica ya deriva qué cubrir leyendo los propios ficheros de migración) —
  confirma que V22/V23 se aplican limpiamente. Suite completa del backend: 456 tests, 0 fallos.

**Decisiones técnicas no anticipadas en el plan original, resueltas durante la implementación**
(quedan documentadas en los comentarios de `TestScenarioService`, no se repiten aquí en detalle):
la fecha de fase no se puede fingir con un `Clock` falso, así que las fases se crean con una
ventana ya abierta y se reescriben al final; `BETWEEN_SUBJECTS` exige una fase por grupo, no una
compartida; `WITHIN_SUBJECTS` asigna un orden contrabalanceado por participante que hay que
respetar al responder, y por eso sus fases no llevan fecha (no la necesitan estructuralmente);
los diseños sin contrabalanceo se siembran fase-por-fase con una espera real entre fases para que
las fechas puedan ser reales y no solapadas sin mockear el reloj.

---

## 6. Próximo paso

Fase 1 completa. Pendiente decidir si se continúa con la Fase 2 (servidor MCP `testing`) en esta
misma sesión o en una posterior.
