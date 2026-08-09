# Auditoría técnica de backend y frontend

**Proyecto:** Plataforma Investigación Pro / Epistelaris  
**Fecha:** 4 de agosto de 2026  
**Documento rector:** `documentacion/metodologia/PROTOCOLO_IMPLANTACION_INGENIERIA_METODOLOGICA.md`  
**Alcance:** árbol de trabajo local disponible durante la auditoría, incluidas modificaciones aún no confirmadas.  
**Método:** revisión estática de arquitectura y código, contraste con el protocolo y ejecución local de lint, pruebas y build.

## 1. Dictamen ejecutivo

El proyecto tiene una **base funcional razonablemente sólida**, pero el protocolo de ingeniería está
todavía en una fase de **adopción parcial**. La calidad del código no es homogénea: seguridad,
validaciones de dominio y pruebas unitarias muestran buenas decisiones, mientras que modularidad,
contratos, persistencia real, observabilidad, CI completa y composición del frontend siguen por debajo
del objetivo declarado.

No se recomienda comenzar todavía varios módulos SPIRIT/CONSORT en paralelo. Antes debe completarse la
ola P0 del protocolo y establecer una primera capacidad vertical que sirva de patrón.

### Estado resumido

| Área | Estado | Dictamen |
|---|---|---|
| Backend funcional | Parcialmente conforme | Capas claras, DTO, transacciones, autorización y Strategy/Registry; falta modularidad y hay servicios sobredimensionados |
| Frontend funcional | Parcialmente conforme | API centralizada, hooks y buenas pruebas de comportamiento; páginas monolíticas, reglas duplicadas y estado complejo |
| Pruebas | Parcialmente conforme | 390 backend + 112 frontend en verde; faltan PostgreSQL, migraciones, contratos, E2E y concurrencia real |
| CI/CD | No conforme | La única acción ejecuta backend; no incluye ninguna puerta frontend ni las puertas R3 del protocolo |
| Seguridad y auditoría | Parcialmente conforme | Buen control de propiedad y auditoría de aleatorización; contrato de errores y observabilidad insuficientes |
| Gobierno técnico | No conforme | No hay ADR, CODEOWNERS, plantilla de PR ni OpenAPI versionado como artefacto |
| Adopción global del protocolo | Inicial | No se cumplen todavía los criterios de la sección 23 |

## 2. Verificaciones ejecutadas

| Verificación | Resultado | Observaciones |
|---|---|---|
| `mvn test` | **Pasa** | 390 pruebas, 0 fallos, 0 errores, 0 omitidas; 65,7 s de ejecución total observada |
| JaCoCo | **Provisional** | 64,3 % líneas y 52,7 % ramas; el JDK local 25 provoca errores de instrumentación con JaCoCo 0.8.12, por lo que debe repetirse con JDK 21 |
| `npm test` | **Pasa** | 17 archivos, 112 pruebas, 0 fallos; 16,05 s, sin los timeouts descritos por la línea base del protocolo |
| `npm run build` | **Pasa con aviso** | JS principal de 725,12 kB (207,78 kB gzip); Vite avisa de chunk mayor de 500 kB |
| `npm run lint` | **Falla** | 10 errores `no-undef` en el arnés local `frontend/e2e`; el código `src` no produjo errores en esta ejecución |

La ejecución de Maven local se realizó con Java 25 aunque el proyecto declara Java 21. CI sí configura
Temurin 21. Conviene fijar o comprobar la toolchain local para que las mediciones sean reproducibles.

## 3. Fortalezas que deben conservarse

1. **Los controladores publican DTO, no entidades JPA.** Se mantiene la separación básica exigida por
   las secciones 3.2, 5.3 y 14.
2. **Las transacciones están ubicadas en servicios.** Las operaciones de escritura importantes usan
   `@Transactional`, evitando transacciones accidentales en controladores.
3. **Strategy + Registry ya es una realidad.** `DesignTypeRulesRegistry` y sus estrategias por diseño
   son el patrón más alineado con el catálogo autorizado y cuentan con pruebas específicas.
4. **La autorización no descansa solo en el rol.** `OwnershipChecker` se usa en servicios para validar
   propiedad y colaboración, reduciendo el riesgo de IDOR.
5. **La aleatorización tiene decisiones R3 valiosas.** `AllocationService` usa bloqueo pesimista,
   constraints de unicidad, secuencia oculta, compromiso/digest y eventos de auditoría.
6. **Existe una capa API frontend única.** Axios se encapsula en `src/api/client.js`; no se encontraron
   llamadas Axios directas desde componentes.
7. **Las pruebas frontend priorizan comportamiento accesible.** Hay casos por rol/nombre, teclado,
   consentimiento, estados vacíos y validaciones preventivas.
8. **La línea base de pruebas ha mejorado.** Las dos suites que el protocolo consideraba inestables
   pasaron sin timeout durante esta auditoría.

## 4. Hallazgos prioritarios

### P0-1 — La CI no representa la Definition of Done

**Severidad:** alta  
**Evidencia:** `.github/workflows/ci.yml` define un único job con `./mvnw -B verify` y JaCoCo. No ejecuta
lint, pruebas ni build frontend, PostgreSQL, compatibilidad de contrato, migraciones, análisis estático,
documentación o E2E.  
**Incumplimiento:** secciones 3.3, 11.3, 12.1 y 22/P0.  
**Impacto:** `master` puede aceptar una regresión frontend o una migración incompatible aunque la acción
esté verde. El lint local ya demuestra que hoy esa puerta fallaría.  
**Recomendación:** dividir la acción en jobs paralelos `backend-unit`, `backend-package`,
`frontend-lint`, `frontend-test`, `frontend-build`; añadir después PostgreSQL/migraciones/contrato y
E2E para cambios R3. Hacer requeridos los jobs en protección de rama.

### P0-2 — La aleatorización R3 no está probada contra PostgreSQL ni bajo concurrencia real

**Severidad:** alta  
**Evidencia:** `AllocationService` usa `PESSIMISTIC_WRITE` en
`AllocationSpecificationRepository.findByIdForUpdate` y en `AllocationSlotRepository`, pero
`AllocationServiceTest` usa Mockito. `pom.xml` no contiene Testcontainers y no existen `@DataJpaTest`,
contenedores PostgreSQL ni pruebas de migración.  
**Incumplimiento:** secciones 9.1–9.5, 10.3, 13.4 y 22/P1.  
**Impacto:** los tests actuales no demuestran exclusión mutua, consumo exactamente una vez, semántica
de locks, constraints ni compatibilidad Flyway sobre el motor de producción.  
**Recomendación:** incorporar Testcontainers PostgreSQL y cubrir al menos: dos reservas simultáneas,
agotamiento, repetición/idempotencia, rollback parcial, unicidad y migración completa desde cero.

### P0-3 — El contrato de errores no cumple el protocolo y puede filtrar detalles de base de datos

**Severidad:** alta  
**Evidencia:** `dto/ErrorResponse.java` solo expone `status` y `message`. El protocolo exige `code`,
`message`, `field`, `requirement` y `correlationId` cuando aplique. Además,
`GlobalExceptionHandler.handleDataIntegrity` devuelve al cliente el mensaje de la causa JDBC si mide
menos de 400 caracteres.  
**Incumplimiento:** secciones 14, 15 y 16.1.  
**Impacto:** el frontend no puede reaccionar mediante códigos estables; los mensajes dependen del
driver y pueden revelar nombres de constraints, tablas o valores.  
**Recomendación:** definir un error versionado y estable, mapear constraints conocidos a códigos de
dominio, añadir `correlationId` y reservar el detalle JDBC exclusivamente para logs sanitizados.

### P0-4 — El lint no está verde y el arnés E2E no está integrado

**Severidad:** alta para la puerta de entrega, media para producto  
**Evidencia:** `npm run lint` devuelve 10 errores en `frontend/e2e/get-token.mjs` y
`frontend/e2e/rules-check.mjs`. El directorio `frontend/e2e/` está ignorado por Git, no hay script E2E
en `package.json` ni dependencia Playwright de ejecución, y la CI no lo usa.  
**Incumplimiento:** secciones 9.2, 10.6, 11.3, 12.1 y 22/P0.  
**Impacto:** existe un arnés local no reproducible y una puerta lint que falla según el contenido de
cada máquina.  
**Recomendación:** decidir si el arnés se convierte en suite mantenida y versionada. Si sí, añadir
Playwright, configuración, fixtures sin secretos y job CI; si no, excluirlo explícitamente del lint y
no considerarlo evidencia E2E.

### P0-5 — Las nuevas migraciones siguen la convención antigua

**Severidad:** media-alta  
**Evidencia:** la migración actual `V12__add_organization_affiliations.sql` usa entero consecutivo; el
protocolo exige timestamps UTC para migraciones nuevas, por ejemplo
`V20260804_171500__...`.  
**Incumplimiento:** secciones 13.2 y 22/P0.  
**Impacto:** eleva la probabilidad de colisión al trabajar en paralelo.  
**Recomendación:** si V12 aún no se ha aplicado en ningún entorno persistente, renombrarla antes de
integrar. Si ya fue aplicada, no editarla ni renumerarla: adoptar timestamp solo desde la siguiente.

### P0-6 — Falta gobierno técnico mínimo

**Severidad:** media-alta  
**Evidencia:** no existen `documentacion/adr/`, `.github/CODEOWNERS` ni plantilla de pull request. No se
encontró un artefacto OpenAPI YAML/JSON versionado; solo configuración de springdoc en tiempo de
ejecución. La protección de rama no puede comprobarse desde el árbol local.  
**Incumplimiento:** secciones 14, 17.4, 19 y 22/P0.  
**Impacto:** las decisiones no quedan trazadas y no hay prueba automatizable de compatibilidad del API.  
**Recomendación:** crear ADR 0001 (monolito modular), ADR de migraciones, CODEOWNERS, plantilla PR y
snapshot OpenAPI validado en CI.

## 5. Hallazgos de backend

### B-1 — La organización sigue siendo horizontal, también para código nuevo

**Severidad:** alta para la evolución, media para el funcionamiento actual  
**Evidencia:** el backend contiene paquetes raíz `controller`, `service`, `repository`, `dto`, `model` y
`validation`; no existen módulos funcionales `protocol`, `standards`, `compliance`, etc. El trabajo
actual de afiliaciones añade clases a esos mismos paquetes horizontales. Tampoco hay ArchUnit, Spring
Modulith o una prueba equivalente de dependencias.  
**Incumplimiento:** secciones 5.1–5.3 y 22/P1.  
**Recomendación:** no mover masivamente el legado. Crear la siguiente capacidad nueva dentro de un
módulo funcional con `domain/application/adapter`, publicar su API y añadir una prueba de límites.

### B-2 — `StatsService` es un God Service y mezcla consulta, dominio estadístico y reporting

**Severidad:** media-alta  
**Evidencia:** `StatsService.java` tiene 1.561 líneas, depende de siete repositorios además de
`OwnershipChecker`, calcula descriptivos, comparaciones, ANOVA, t-tests, TOST, fiabilidad,
correlaciones, cualitativo, longitudinal, potencia y generación de informe.  
**Principios afectados:** SRP, OCP, Command–Query Separation y proyecciones de lectura (5.5, 6.3–6.5).  
**Impacto:** alto coste de cambio, pruebas extensas y riesgo de regresiones cruzadas.  
**Recomendación:** separar casos de consulta (`OverviewQuery`, `ReliabilityQuery`,
`RelationshipsQuery`, etc.), extraer políticas/cálculos puros y usar proyecciones específicas.

### B-3 — Las analíticas cargan grafos completos y realizan agregación en memoria

**Severidad:** media-alta  
**Evidencia:** `StatsService` carga todas las inscripciones y respuestas del experimento y luego agrupa
y filtra en Java; además consulta preguntas fase por fase.  
**Incumplimiento:** sección 5.5.  
**Impacto:** memoria y latencia crecen con participantes × preguntas × fases; riesgo de N+1 por
relaciones lazy.  
**Recomendación:** introducir proyecciones de lectura y agregaciones SQL controladas, medir con datos
representativos y conservar cálculos estadísticos puros donde SQL no aporte claridad.

### B-4 — Las máquinas de estado son explícitas solo parcialmente

**Severidad:** media  
**Evidencia:** `ExperimentService.applyStatusTransition` centraliza parte de la transición, pero otras
entidades cambian estado mediante setters distribuidos por servicios (`Enrollment`, invitaciones,
colaboradores, afiliaciones y asignación). No hay una tabla/política común con resultado enriquecido ni
eventos de auditoría generales.  
**Incumplimiento:** secciones 6.2, 6.4 y 15.  
**Recomendación:** empezar por ciclos R3: comando explícito, política pura, transición cerrada en el
agregado, evento y pruebas positivas/negativas. No introducir una librería de state machine todavía.

### B-5 — Observabilidad y auditoría son puntuales

**Severidad:** media-alta  
**Evidencia:** no se encontraron `correlationId`, MDC, métricas de casos de uso ni Micrometer/Actuator.
La auditoría append-only existe para aleatorización, pero no de forma transversal para activación,
finalización, invitaciones, cambios de rol o afiliación.  
**Incumplimiento:** secciones 15 y 16.1.  
**Recomendación:** introducir filtro de correlación, logging estructurado y un puerto de auditoría
append-only; instrumentar primero comandos irreversibles y accesos sensibles.

### B-6 — Cobertura desigual y sin umbrales

**Severidad:** media  
**Evidencia:** JaCoCo global provisional: 64,3 % líneas / 52,7 % ramas. Servicios: 72,4 % líneas;
validación: 93,3 %; seguridad: 90,3 %; herramientas MCP: 4,4 %. `pom.xml` genera informe, pero no define
reglas `check` ni presupuesto de no regresión.  
**Incumplimiento:** sección 9.4.  
**Recomendación:** repetir la línea base con JDK 21, excluir solo código trivial justificadamente y
añadir cobertura de código cambiado/umbrales a capacidades R3, no un porcentaje global arbitrario.

## 6. Hallazgos de frontend

### F-1 — Reglas metodológicas duplicadas en React

**Severidad:** alta  
**Evidencia:** `useExperimentDetail.js:101-153` replica reglas por `designType` para activar un
experimento (número de fases, grupos, fechas y preguntas). Las pruebas frontend fijan esas reglas en
paralelo a las pruebas backend.  
**Incumplimiento:** secciones 5.4, 14 y 21.  
**Impacto:** el mensaje preventivo puede divergir de la autoridad backend al evolucionar una regla.  
**Recomendación:** exponer una consulta de preparación/validación con resultados enriquecidos
(`code`, severidad, explicación, remediation). El frontend puede conservar checks puramente de forma,
pero no decidir validez metodológica.

### F-2 — Páginas y hooks monolíticos con estado difícil de razonar

**Severidad:** media-alta  
**Evidencia:** `ResponsesAnalytics.jsx` tiene 1.030 líneas y 21 `useState`;
`useExperimentDetail.js`, 272 líneas y 18 `useState`; `useQuestionnaire.js`, 385 líneas y 17
`useState`; `ProfileResearcher.jsx`, 578 líneas y 14 `useState`.  
**Incumplimiento:** sección 5.4, que exige reducer o máquina local para formularios/estados complejos.  
**Recomendación:** dividir por capacidad y estado de vista; introducir reducers para flujos con estados
mutuamente excluyentes y extraer componentes de presentación probados por comportamiento.

### F-3 — La organización por capacidad aún no se ha adoptado

**Severidad:** media  
**Evidencia:** continúan carpetas globales `api`, `hooks`, `pages`, `components`; páginas y tabs importan
directamente adaptadores globales. No hay `features/<capability>/api|model|hooks|components|pages`.  
**Incumplimiento:** sección 5.4.  
**Recomendación:** aplicar la estructura objetivo solo a la próxima capacidad vertical y migrar legado
cuando sea tocado, evitando una reorganización masiva.

### F-4 — `ResponsesAnalytics` mezcla coordinación, transformación, exportación y presentación

**Severidad:** media-alta  
**Evidencia:** importa ocho adaptadores API, transforma DTO a variantes snake_case/camelCase, consulta
preguntas secuencialmente por cada fase, genera TXT/CSV en el navegador y renderiza múltiples análisis.  
**Impacto:** acoplamiento fuerte al contrato, N+1 HTTP y dificultad para probar estados de carga/error.  
**Recomendación:** crear un hook/caso de uso de vista, mapper de modelo de vista, endpoint/proyección de
analítica compuesto y adaptador de exportación separado.

### F-5 — Bundle único sobredimensionado y rutas cargadas de forma eager

**Severidad:** media  
**Evidencia:** `router/index.jsx` importa todas las páginas estáticamente. El build produce un chunk JS
principal de 725,12 kB y Vite avisa al superar 500 kB; además hay imágenes individuales cercanas o
superiores a 1 MB.  
**Recomendación:** `React.lazy`/`Suspense` por ruta o capacidad, chunk separado para Recharts/analítica y
optimización de imágenes. Definir presupuesto de bundle en CI.

### F-6 — Manejo de 401 redirige a una ruta inexistente

**Severidad:** media  
**Evidencia:** `src/api/client.js:28` redirige a `/error/token-expired`; `src/router/index.jsx` no declara
esa ruta, por lo que termina en `NotFound`.  
**Impacto:** una sesión caducada produce una experiencia incorrecta y pierde el destino de retorno.  
**Recomendación:** centralizar el evento de sesión expirada en autenticación, cerrar/renovar sesión y
redirigir a una ruta real con `returnTo` seguro.

### F-7 — No existe medición de cobertura frontend ni prueba sistemática de accesibilidad

**Severidad:** media  
**Evidencia:** no hay proveedor/configuración de coverage ni umbrales Vitest. Hay buenas pruebas
accesibles puntuales, pero no axe, E2E de foco/lector de pantalla ni matriz de estados para todos los
recorridos críticos.  
**Recomendación:** medir primero la línea base; añadir cobertura de código cambiado y axe en
componentes compartidos/recorridos R3, sin convertir el porcentaje en única puerta.

## 7. Plan de remediación recomendado

### Semana 1 — Estabilizar P0

1. Hacer verde `frontend-lint` y decidir el destino del arnés E2E local.
2. Añadir jobs frontend separados a CI y hacerlos requeridos.
3. Ejecutar backend con JDK 21 reproducible y fijar duración/cobertura base.
4. Crear CODEOWNERS, plantilla de PR y ADR 0001.
5. Adoptar timestamp UTC para la próxima migración conforme a la regla de no editar migraciones ya
   aplicadas.

### Semanas 2–3 — Cerrar riesgos R3

1. Añadir Testcontainers PostgreSQL y pruebas de migración/locks/concurrencia para aleatorización.
2. Versionar OpenAPI y validar compatibilidad.
3. Introducir contrato de error estable, correlación y sanitización JDBC.
4. Crear un E2E mínimo real para configurar, bloquear y consumir una asignación.

### Semanas 3–5 — Primera capacidad patrón

1. Crear un módulo funcional pequeño con arquitectura hexagonal ligera y prueba de dependencias.
2. Añadir política/máquina de estados explícita, auditoría y feature flag backend.
3. Crear su feature frontend con API, modelo de vista, hook y componentes separados.
4. Recorrer completa la Definition of Ready/Done antes de abrir otros agregados en paralelo.

### Después — Deuda estructural incremental

1. Descomponer `StatsService` por consultas y políticas puras.
2. Dividir `ResponsesAnalytics` y eliminar el N+1 HTTP.
3. Sustituir reglas metodológicas React por resultados enriquecidos del backend.
4. Aplicar code splitting, presupuesto de bundle, métricas y auditoría transversal.

## 8. Criterio de salida de esta auditoría

La adopción puede considerarse en un nivel aceptable para ampliar SPIRIT/CONSORT cuando, como mínimo:

- backend y frontend sean checks requeridos y estén verdes;
- la aleatorización tenga pruebas PostgreSQL y de concurrencia;
- exista un OpenAPI versionado y un contrato de error estable;
- haya ADR 0001, CODEOWNERS y plantilla PR;
- una capacidad vertical haya validado límites modulares, feature flag, auditoría, E2E y rollback;
- las migraciones nuevas usen timestamps y se prueben desde cero y desde la release anterior.

Hasta entonces, el proyecto es **operable como prototipo evolucionado**, pero no cumple aún el estándar
de ingeniería que él mismo define para capacidades metodológicas R3/R4.
