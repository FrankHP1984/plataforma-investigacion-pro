# Protocolo profesional de implantación e ingeniería metodológica

> Estándar de trabajo para desarrollar, probar, integrar, versionar y desplegar las capacidades
> metodológicas de Epistelaris de forma incremental y trazable.

| Metadato | Valor |
|---|---|
| Estado | Propuesta normativa para adopción |
| Versión | 0.1 |
| Fecha | 4 de agosto de 2026 |
| Repositorio | `plataforma-investigacion-pro` |
| Rama estable actual | `master` |
| Arquitectura actual | Monolito Spring Boot + aplicación React |
| Ámbito inicial | SPIRIT, CONSORT, protocolo, conformidad, ejecución e informes |
| Documento relacionado | [Guía de implementación SPIRIT/CONSORT](./GUIA_IMPLEMENTACION_SPIRIT_CONSORT.md) |

## 1. Finalidad

Este protocolo establece cómo convertir una decisión metodológica en software desplegable sin perder
su significado científico, su trazabilidad ni la estabilidad del producto. Define:

- qué debe acordarse antes de programar;
- qué líneas pueden desarrollarse en paralelo;
- qué dependencias obligan a trabajar secuencialmente;
- qué patrones arquitectónicos deben utilizarse;
- qué pruebas exige cada tipo de cambio;
- cómo integrar cambios incompletos sin exponerlos;
- cómo gestionar ramas, commits, revisiones y versiones;
- qué evidencias son necesarias para declarar una característica terminada.

Es un estándar de ingeniería. No sustituye la guía metodológica ni decide por sí mismo qué requisito
científico es correcto. Su función es garantizar que esa decisión se implemente de forma coherente,
verificable y mantenible.

## 2. Lenguaje normativo

En este documento:

- **DEBE / NO DEBE** indica un requisito obligatorio.
- **DEBERÍA / NO DEBERÍA** indica la opción recomendada; apartarse exige justificación.
- **PUEDE** indica una opción permitida.

Toda excepción a un **DEBE** requiere un registro de decisión, responsable, riesgo, plazo y medida
compensatoria.

## 3. Línea base del proyecto

### 3.1 Arquitectura y herramientas existentes

- Java 21 y Spring Boot 4.1.
- Spring MVC, Spring Data JPA, Spring Security y Jakarta Validation.
- PostgreSQL en producción y H2 en parte de las pruebas.
- Migraciones Flyway versionadas.
- MCP embebido mediante Spring AI.
- React 18, Vite, React Router y CSS Modules.
- JUnit 5, Mockito, pruebas MVC y JaCoCo en backend.
- Vitest y Testing Library en frontend.
- GitHub Actions con `mvnw verify` y publicación del informe JaCoCo.

### 3.2 Fortalezas actuales que deben conservarse

- Separación básica entre controladores, servicios, repositorios, DTO, modelos y validadores.
- Estrategias registradas para reglas por `DesignType`.
- Uso de transacciones en operaciones de negocio.
- Migraciones incrementales.
- Pruebas de reglas, servicios, controladores, seguridad, MCP y componentes React.
- Versionado y auditoría ya introducidos en el motor de aleatorización.
- Commits recientes próximos a Conventional Commits.

### 3.3 Brechas que este protocolo debe corregir

- El código está organizado principalmente por capas horizontales; los nuevos dominios necesitan
  límites funcionales explícitos para permitir trabajo paralelo.
- La integración continua actual ejecuta el backend, pero no lint, pruebas ni build del frontend.
- H2 no reproduce todas las garantías, bloqueos y particularidades de PostgreSQL.
- No existe todavía una suite end-to-end de navegador.
- No hay protección de rama, plantilla de PR, `CODEOWNERS`, ADR ni política de versiones documentados.
- Las migraciones usan enteros consecutivos, con riesgo de colisión cuando varias ramas las crean en
  paralelo.
- La suite frontend presenta en la línea base dos pruebas agotadas por tiempo; una rama no debe
  considerarse estable mientras la línea base obligatoria no sea verde.
- La ejecución de auditoría de `mvn test` no terminó dentro de 300 segundos. La suite backend necesita
  instrumentación, separación de tiempos de resolución/arranque/prueba y un límite explícito para que
  un bloqueo o una degradación no se confundan con una ejecución lenta normal.

La adopción de este protocolo comienza estabilizando esta línea base. No se elevará el umbral de
calidad sobre una suite roja sin registrar primero qué fallos son preexistentes y quién los resolverá.
Estas mediciones proceden del árbol de trabajo disponible durante la auditoría; la línea base oficial
debe fijarse después en CI sobre un commit limpio e identificable.

## 4. Modelo operativo de implantación

### 4.1 Unidad de cambio

La unidad de planificación será una **capacidad vertical verificable**, no una tabla, pantalla o clase
aislada. Por ejemplo:

> Congelar una versión de protocolo y demostrar que no puede modificarse sin una enmienda.

Una capacidad incluye, cuando aplique:

- decisión metodológica;
- modelo y migración;
- reglas de dominio;
- caso de uso;
- API;
- interfaz;
- MCP;
- autorización;
- auditoría;
- pruebas;
- documentación;
- observabilidad;
- activación mediante bandera.

### 4.2 Contratos antes que implementaciones

Antes de abrir trabajos paralelos DEBEN fijarse:

1. vocabulario y significados;
2. estados y transiciones;
3. identificadores estables;
4. propietario de cada dato;
5. contrato API y errores;
6. eventos de dominio necesarios;
7. reglas de autorización;
8. criterios de aceptación;
9. estrategia de migración;
10. pruebas de contrato.

El contrato puede evolucionar, pero un cambio durante una ola de implementación requiere avisar a
todas las líneas consumidoras y actualizar primero las pruebas compartidas.

### 4.3 Integración continua y entrega incremental

`master` DEBE mantenerse desplegable. Las características incompletas se integrarán mediante:

- API aditiva;
- estados que no afecten a experimentos existentes;
- banderas de característica;
- rutas o componentes no visibles;
- evaluaciones en modo informativo antes de imponer bloqueos;
- migraciones expandir–migrar–contraer.

No se mantendrán ramas de integración de larga duración para ocultar trabajo incompleto.

## 5. Arquitectura objetivo

### 5.1 Monolito modular

Se conservará un único despliegue de backend. No se introducirán microservicios para resolver un
problema de organización interna. El objetivo es un **monolito modular** con límites verificables,
transacciones locales y capacidad de evolucionar sin acoplamiento accidental.

Los módulos funcionales iniciales serán:

```text
protocol        identidad, versiones, objetivos, desenlaces y enmiendas
standards       catálogo versionado de estándares e ítems
compliance      aplicabilidad, evaluaciones, evidencias y bloqueos
allocation      especificaciones, secuencia, consumo y auditoría
execution       flujo de participantes, desviaciones y eventos
analysis        planes, poblaciones analíticas y resultados
reporting       instantáneas, checklist, diagramas y exportaciones
identity        usuarios, permisos y responsabilidades
experiment      compatibilidad con el agregado operativo existente
mcp             adaptadores MCP hacia casos de uso publicados
```

La migración desde los paquetes horizontales actuales será incremental. El código nuevo se creará en
módulos funcionales; el código antiguo se moverá únicamente cuando una capacidad lo toque y existan
pruebas de caracterización.

Spring Modulith PUEDE introducirse primero como dependencia de pruebas para verificar módulos y
detectar ciclos. Su documentación oficial permite validar límites y probar módulos de aplicación de
forma aislada. No se adoptarán eventos asíncronos ni dependencias nuevas solo para aparentar
modularidad.

### 5.2 Estructura interna de un módulo

Cada módulo nuevo seguirá una arquitectura hexagonal ligera:

```text
<module>/
  domain/          agregados, entidades, valores, políticas y eventos
  application/     comandos, consultas, casos de uso y puertos
  adapter/in/      REST, MCP, importación y tareas programadas
  adapter/out/     JPA, exportación, almacenamiento y servicios externos
  config/          ensamblaje específico del módulo
```

No se exige crear una interfaz por cada clase. Un puerto se justifica cuando separa el dominio de una
tecnología, facilita una prueba relevante o representa un contrato entre módulos.

### 5.3 Reglas de dependencia

- Dominio NO DEBE depender de controladores, DTO REST, MCP, JPA ni componentes React.
- Adaptadores de entrada llaman a casos de uso; no contienen reglas metodológicas.
- Casos de uso coordinan transacciones y agregados.
- Un módulo consume la API publicada de otro, no sus repositorios ni clases internas.
- Las dependencias entre módulos DEBEN formar un grafo sin ciclos.
- Las invariantes que requieren consistencia inmediata permanecen síncronas y transaccionales.
- Los eventos se usan para notificar hechos consumados, no para ocultar una llamada esencial.

### 5.4 Organización del frontend

El frontend se organizará progresivamente por capacidad, manteniendo componentes compartidos solo
cuando exista reutilización real:

```text
features/protocol/
  api/             adaptador HTTP y mapeo de errores
  components/      componentes de presentación
  hooks/           coordinación de casos de uso de la vista
  pages/           composición y navegación
  model/           estados y transformaciones de vista
  tests/           fixtures y recorridos de la capacidad
```

Reglas:

- Los componentes de presentación no llaman directamente a Axios.
- Los adaptadores API no contienen decisiones metodológicas.
- Los hooks coordinan carga y comandos, pero el backend sigue siendo la autoridad.
- Los formularios complejos usan un reducer o máquina de estados local explícita en lugar de una
  colección de booleanos incompatibles.
- No se introduce un almacén global mientras contexto, estado local y composición sean suficientes.
- Las respuestas del servidor se transforman en un modelo de vista; no se propagan DTO sin control
  por toda la interfaz.
- Los componentes compartidos deben ser accesibles, documentados y probados por comportamiento.

### 5.5 Persistencia y proyecciones

El modelo de escritura protege invariantes. Las matrices de conformidad, paneles e informes pueden
usar consultas y proyecciones específicas para evitar cargar agregados completos. Una proyección no
se convierte en fuente de verdad ni permite comandos. Los constraints de base de datos deben reforzar
las invariantes que puedan expresarse de forma fiable: unicidad, claves, estados referenciados y
relaciones obligatorias.

## 6. Catálogo de patrones autorizado

### 6.1 Agregado y objeto de valor

Usar agregados para proteger invariantes y límites de transacción:

- `ProtocolVersion` controla congelación y enmienda.
- `ComplianceAssessment` controla estados y evidencias.
- `AllocationSpecification` controla versión, bloqueo y consumo.
- `ExecutionSnapshot` controla cierre e inmutabilidad.

Usar objetos de valor para conceptos como versión, código de ítem, razón de asignación, estado de
evidencia o unidad de análisis. Deben validar su propio formato y ser inmutables.

### 6.2 Máquina de estados explícita

Los ciclos de vida se modelarán mediante enum, tabla de transiciones y política de autorización. No se
repartirán condicionales incompatibles por controladores y componentes.

```text
DRAFT -> IN_REVIEW -> FROZEN -> AMENDED/SUPERSEDED -> CLOSED
```

Cada transición debe tener comando, precondiciones, evento de auditoría y pruebas de transiciones
permitidas y prohibidas. No se añadirá una librería de state machine mientras el modelo explícito sea
suficiente.

### 6.3 Strategy + Registry

Continuar el patrón ya usado en `DesignTypeRulesRegistry` para:

- reglas de aplicabilidad por estándar;
- extensiones por diseño;
- generadores de informes;
- algoritmos de asignación;
- validadores por tipo de desenlace.

El registro DEBE fallar al arrancar o en una prueba arquitectónica si falta una estrategia obligatoria
o hay dos para la misma clave.

### 6.4 Specification / Policy

Las reglas combinables —aplicabilidad, bloqueo, activación, publicación— se expresarán como políticas
con resultado enriquecido:

```text
PolicyResult
- satisfied
- code
- severity
- explanation
- evidenceRequired
- remediation
```

Evitar booleanos sin explicación. Las políticas puras deben poder probarse sin Spring ni base de
datos.

### 6.5 Command–Query Separation

Se aplicará CQRS ligero:

- comandos explícitos para congelar, activar, enmendar, cerrar o publicar;
- consultas y proyecciones optimizadas para matrices, paneles e informes;
- una misma base de datos y una misma transacción cuando sea apropiado.

No se implantará event sourcing. La auditoría append-only no implica reconstruir todo el estado a
partir de eventos.

### 6.6 Domain Event

Publicar eventos para desacoplar reacciones posteriores:

```text
ProtocolFrozen
ProtocolAmended
ParticipantRandomized
StudyClosed
ComplianceAssessmentCompleted
```

El evento se emite después de validar la invariante. Si una reacción debe sobrevivir a fallos o salir
del proceso, se evaluará un outbox transaccional. No se incorporará antes de existir esa necesidad.

### 6.7 Adapter / Anti-corruption Layer

El modelo metodológico nuevo no debe adoptar las limitaciones semánticas de `Experiment`. Un adaptador
traducirá entre el agregado operativo heredado y `ResearchProtocol`/`StudyDesignProfile`. Las
inferencias ambiguas producirán `PENDIENTE`, no valores inventados.

### 6.8 Repository

Cada agregado tendrá un punto de persistencia claro. Los módulos no compartirán repositorios JPA. Las
consultas transversales de informe usarán proyecciones de lectura, no navegación accidental de un
grafo de entidades.

### 6.9 Snapshot

Al congelar un protocolo, cerrar un estudio o emitir un informe se generará una instantánea inmutable
con versión de datos, estándar, algoritmo y software. Una exportación histórica no debe cambiar
porque se actualice una descripción o regla futura.

### 6.10 Feature Flag

Las características grandes se integrarán ocultas con banderas evaluadas en backend. Una bandera de
frontend sin protección de backend no es control. Cada bandera debe tener propietario, fecha de
retirada y comportamiento por defecto seguro.

## 7. Trabajos que pueden desarrollarse en paralelo

### 7.1 Grafo de dependencias

```mermaid
flowchart LR
    A[Contratos y ADR] --> B[Catálogo de estándares]
    A --> C[Núcleo de protocolo]
    A --> D[Infraestructura de pruebas y CI]
    B --> E[Motor de conformidad]
    C --> E
    C --> F[Adaptadores Experiment/API]
    D --> E
    F --> G[Interfaz y MCP]
    E --> G
    E --> H[Flujo SPIRIT]
    H --> I[Ejecución y desviaciones]
    I --> J[Informe CONSORT]
    J --> K[Extensiones por diseño]
    D --> G
    D --> I
    D --> J
```

### 7.2 Carriles paralelos iniciales

| Carril | Trabajo | Puede comenzar cuando | No debe modificar |
|---|---|---|---|
| Arquitectura | ADR, vocabulario, contratos, módulos | Inmediatamente | Lógica de producto sin aceptación |
| Calidad | CI frontend, PostgreSQL de prueba, E2E, plantillas | Inmediatamente | Reglas metodológicas |
| Estándares | Catálogo e importación revisada | Contrato de catálogo aprobado | Protocolo |
| Protocolo | Versiones, objetivos y desenlaces | Estados y API acordados | Motor de conformidad interno |
| UX | Navegación, formularios y estados con mocks | OpenAPI y códigos de error fijados | Reglas de backend |
| MCP | Recursos y prompts de solo lectura | Casos de uso publicados | Repositorios JPA |
| Documentación | Guías, ejemplos y registro de decisiones | Desde el inicio | Afirmaciones no verificadas |

### 7.3 Trabajo que debe serializarse

No se realizarán en paralelo sin coordinación explícita:

- cambios incompatibles al mismo contrato API;
- dos modificaciones simultáneas del mismo agregado;
- numeración y orden final de migraciones Flyway;
- cambios en enums persistidos;
- transición de modo informativo a bloqueante;
- renombrado o movimiento masivo de paquetes;
- cambios en autenticación, autorización o secuencia de asignación;
- publicación de una nueva versión del catálogo de estándares.

### 7.4 Regla de propiedad temporal

Cada agregado, contrato y migración en curso tendrá una persona propietaria visible en la tarea. La
propiedad no concede exclusividad permanente; evita que dos ramas cambien simultáneamente la misma
fuente de verdad.

## 8. Olas de implantación

### Ola 0 — Estabilización

- Hacer verde y determinista el backend y el frontend.
- Añadir frontend lint/test/build a CI.
- Medir duración y separar pruebas lentas.
- Proteger `master`.
- Crear plantilla de PR, `CODEOWNERS` y directorio de ADR.
- Actualizar la guía de aleatorización respecto de `af8dfa3`.

**Salida:** la línea base es reproducible y cualquier regresión se detecta.

### Ola 1 — Contratos y cimientos

- ADR de monolito modular.
- Vocabulario y estados.
- catálogo de estándares;
- protocolo y versión mínimos;
- API aditiva y bandera;
- PostgreSQL Testcontainers para persistencia crítica.

**Trabajo paralelo:** catálogo, protocolo, CI y shell de interfaz.

**Salida:** protocolo borrador y evaluación informativa accesibles en entorno de prueba.

### Ola 2 — Núcleo SPIRIT

- objetivos, hipótesis y desenlaces;
- perfil científico de diseño;
- muestra, intervención, análisis, ética y transparencia;
- congelación y enmiendas;
- matriz SPIRIT exportable.

**Trabajo paralelo:** cada subdominio puede avanzar tras fijar contratos; conformidad integra sus
evidencias mediante puertos publicados.

**Salida:** un protocolo puede congelarse y evaluarse sin bloquear estudios antiguos.

### Ola 3 — Integración operativa

- mapeo con experimento, fases, preguntas y asignación;
- puertas de activación;
- permisos y auditoría;
- interfaz y MCP de escritura;
- observabilidad y alertas.

**Salida:** los bloqueos críticos impiden acciones irreversibles y explican la corrección.

### Ola 4 — Ejecución y CONSORT

- eventos de flujo de participantes;
- desviaciones y enmiendas ejecutadas;
- conjuntos analíticos;
- instantánea de cierre;
- diagrama, tabla basal e informe.

**Trabajo paralelo:** flujo, desviaciones, proyecciones e interfaz pueden avanzar sobre contratos de
eventos estables.

**Salida:** expediente reproducible planificado–ejecutado–reportado.

### Ola 5 — Extensiones

Cada extensión será una capacidad independiente sobre el motor común:

1. crossover;
2. factorial;
3. piloto/factibilidad;
4. equivalencia/no inferioridad.

Las extensiones pueden desarrollarse en paralelo solo después de estabilizar el contrato de
aplicabilidad, evidencias y exportación. No compartirán condicionales en un servicio central.

## 9. Protocolo de pruebas por riesgo

### 9.1 Clases de riesgo

| Clase | Ejemplos | Puerta mínima |
|---|---|---|
| R0 | Documentación o estilo sin comportamiento | revisión, enlaces y build |
| R1 | Vista informativa o consulta no crítica | unitarias/componentes + integración básica |
| R2 | Regla de negocio reversible | dominio + persistencia + API + autorización |
| R3 | Metodología, datos, asignación o acción irreversible | R2 + concurrencia + PostgreSQL + E2E + auditoría + revisión experta |
| R4 | Seguridad, privacidad o uso regulado | R3 + análisis de amenazas + revisión independiente + despliegue controlado |

Toda tarea DEBE declarar su clase antes de comenzar. Si existen dudas, se usa la superior.

### 9.2 Pirámide de pruebas

| Capa | Objetivo | Tecnología recomendada | Cuándo se ejecuta |
|---|---|---|---|
| Dominio | Invariantes y políticas | JUnit sin Spring | local y cada PR |
| Aplicación | Casos de uso y coordinación | JUnit + dobles controlados | local y cada PR |
| Persistencia | JPA, constraints, bloqueos y migraciones | PostgreSQL Testcontainers | cada PR afectada |
| Web/seguridad | Contrato HTTP, validación y permisos | MockMvc/Spring Security Test | cada PR |
| Contrato | OpenAPI, DTO, errores y compatibilidad | validación OpenAPI/consumer tests | cada PR |
| Frontend | Comportamiento accesible | Vitest + Testing Library | cada PR |
| MCP | Recursos, tools, prompts, OAuth y permisos | integración MCP | cada PR afectada |
| E2E | Recorridos críticos reales | Playwright | PR crítica y nocturna |
| Rendimiento | latencia, concurrencia y agotamiento | JMeter/Gatling o harness específico | nocturna/pre-release |
| Seguridad | dependencias, código y abuso | Dependabot/CodeQL + casos propios | PR/nocturna |

### 9.3 Regla sobre dobles y bases en memoria

Mockito es apropiado para probar decisiones y coordinación, pero NO demuestra:

- constraints reales;
- semántica de transacciones;
- consultas PostgreSQL;
- bloqueos pesimistas;
- consumo concurrente;
- comportamiento de migraciones.

Toda característica R3 que dependa de persistencia DEBE tener pruebas con PostgreSQL real mediante
contenedor. H2 puede mantenerse para pruebas rápidas que no dependan de diferencias del motor.

### 9.4 Cobertura

La cobertura es una señal, no la definición de calidad. Se aplican estas reglas iniciales:

- Ningún comportamiento crítico aceptado puede quedar sin prueba, aunque la métrica global sea alta.
- El código de dominio nuevo R3 debe alcanzar al menos 90 % de líneas y 85 % de ramas.
- Los adaptadores nuevos deberían alcanzar al menos 80 % de líneas cuando la prueba aporte valor.
- La cobertura global no puede disminuir sin justificación aprobada.
- Código generado, DTO triviales y configuración declarativa pueden excluirse de forma documentada.
- Las reglas metodológicas críticas deberían someterse a mutation testing antes del nivel 4.

Los umbrales se revisarán después de medir la línea base; no se reducirán para hacer pasar una PR.

### 9.5 Pruebas no funcionales obligatorias

Para R3/R4:

- autorización por rol y propiedad;
- idempotencia;
- concurrencia;
- auditabilidad;
- no filtración de datos;
- manejo de errores y reintentos;
- compatibilidad hacia atrás;
- accesibilidad del recorrido;
- tiempos máximos definidos;
- recuperación tras fallo parcial.

## 10. Matriz de pruebas por característica

### 10.1 Versionado de protocolo

- transiciones permitidas y prohibidas;
- inmutabilidad tras congelación;
- creación de enmienda;
- dos congelaciones concurrentes;
- permisos por rol;
- migración de experimentos antiguos;
- exportación histórica idéntica;
- auditoría de actor, fecha y motivo.

### 10.2 Catálogo y motor de conformidad

- carga determinista de cada versión;
- unicidad de código e ítem;
- aplicabilidad por ejemplos y contraejemplos;
- `NO_APLICA` con justificación;
- evaluación repetida con el mismo resultado;
- coexistencia de versiones del estándar;
- golden files de matrices completas;
- prohibición de «cumple» con bloqueos o extensión ausente.

### 10.3 Aleatorización

- propiedades del algoritmo para múltiples muestras y razones;
- reproducción controlada en pruebas con entropía inyectada;
- bloques válidos y balance esperado;
- secuencia no visible antes del cierre;
- consumo exactamente una vez;
- inscripciones concurrentes con PostgreSQL;
- agotamiento de secuencia;
- inmutabilidad tras bloqueo;
- auditoría y permisos;
- ausencia de secretos en logs, DTO, MCP y errores.

No se probará la aleatoriedad mediante una única secuencia afortunada. Se probarán invariantes,
propiedades sobre muchas entradas y uso correcto de una fuente criptográfica.

### 10.4 Flujo de participantes

- transición de cada evento;
- eventos duplicados e idempotencia;
- motivos obligatorios;
- conciliación entre inscripción, respuesta y análisis;
- denominadores por brazo y periodo;
- retirada y tratamiento de datos;
- diagrama estable ante datos incompletos;
- autorización y minimización de identificadores.

### 10.5 Informe CONSORT

- instantánea inmutable;
- números reconciliados con eventos;
- desenlace, momento y denominador correctos;
- intervalos y redondeo sin falsa precisión;
- análisis planificado frente a realizado;
- marcación de análisis post hoc;
- golden files Markdown/PDF si se genera;
- accesibilidad y legibilidad del diagrama;
- regeneración idéntica con la misma instantánea.

### 10.6 Frontend

- pruebas por roles y nombres accesibles, no por estructura interna;
- estados vacío, carga, error, permiso y concurrencia;
- prevención antes de enviar y presentación del error del backend;
- teclado, foco y lector de pantalla;
- responsive en recorridos críticos;
- contrato mock generado o derivado de OpenAPI;
- E2E contra backend real para congelar, activar, enmendar y cerrar.

### 10.7 MCP

- paridad de permisos y validaciones con REST;
- descubrimiento y OAuth de extremo a extremo;
- lectura obligatoria de recursos metodológicos;
- vista previa antes de escritura;
- confirmación para acciones irreversibles;
- auditoría no destructiva;
- resistencia a instrucciones incrustadas en datos del investigador;
- límites de tamaño, codificación UTF-8 y errores compatibles;
- cliente objetivo real en pruebas de aceptación cuando sea posible.

## 11. Ciclo de una característica

### 11.1 Definition of Ready

Una tarea no entra en desarrollo hasta tener:

- [ ] problema y resultado esperado;
- [ ] estándar o decisión metodológica de origen;
- [ ] ejemplos y contraejemplos;
- [ ] clase de riesgo;
- [ ] criterios de aceptación observables;
- [ ] contrato o impacto de contrato;
- [ ] propietario de datos y agregado;
- [ ] autorización;
- [ ] estrategia de migración;
- [ ] plan de pruebas;
- [ ] bandera y plan de retirada, si aplica;
- [ ] dependencias y carril de trabajo;
- [ ] ADR cuando exista decisión arquitectónica.

### 11.2 Desarrollo

Orden recomendado dentro de la rama:

1. prueba de caracterización si se modifica legado;
2. prueba de aceptación del dominio;
3. modelo y política;
4. caso de uso;
5. persistencia y migración;
6. adaptador REST;
7. interfaz/MCP;
8. pruebas de integración y seguridad;
9. documentación y observabilidad;
10. eliminación de código transitorio permitido por la misma entrega.

### 11.3 Definition of Done

- [ ] criterios de aceptación demostrados;
- [ ] todas las pruebas de la clase de riesgo en verde;
- [ ] migración probada desde cero y desde la última versión liberada;
- [ ] contrato y compatibilidad revisados;
- [ ] permisos negativos probados;
- [ ] auditoría y logs revisados;
- [ ] documentación, MCP e interfaz coherentes;
- [ ] cobertura no degradada;
- [ ] bandera con propietario y fecha de retirada;
- [ ] revisión metodológica para reglas científicas;
- [ ] revisión de seguridad para R4;
- [ ] PR aprobada y CI completa;
- [ ] evidencia de prueba enlazada en la tarea;
- [ ] plan de despliegue y reversión proporcional al riesgo.

## 12. Integración continua

### 12.1 Checks obligatorios por pull request

Ejecutar como trabajos paralelos:

```text
backend-unit
backend-integration-postgres
backend-package
frontend-lint
frontend-test
frontend-build
contract-compatibility
migration-validation
security-static
documentation-links
```

Una PR R3 añade E2E del recorrido afectado y pruebas de concurrencia. Los checks requeridos no pueden
omitirse mediante reintentos silenciosos.

### 12.2 Suite nocturna

- E2E completa en navegadores soportados;
- pruebas de rendimiento y concurrencia;
- análisis de dependencias;
- mutation testing de reglas críticas;
- regeneración de informes patrón;
- comprobación de enlaces;
- restauración de copia y migración de una base representativa anonimizada.

### 12.3 Presupuesto temporal

- feedback unitario local: objetivo inferior a 2 minutos;
- checks ordinarios de PR: objetivo inferior a 10 minutos mediante paralelización;
- pruebas R3: pueden ejecutarse en un trabajo separado, pero siguen siendo bloqueantes;
- suite nocturna: sin límite corto, con alerta ante degradación superior al 20 %.

Una prueba lenta debe clasificarse y optimizarse; no se aumentará indefinidamente el timeout para
ocultar bloqueo, fuga de recursos o flakiness.

### 12.4 Política de pruebas inestables

- Una prueba que falla intermitentemente es un defecto.
- Reejecutar puede aportar diagnóstico, pero no convertir un fallo en éxito.
- Una cuarentena exige tarea, propietario y fecha máxima de resolución.
- Ninguna prueba R3/R4 puede permanecer en cuarentena para liberar.
- Se registrará tasa de flakiness por archivo y duración p95.

## 13. Migraciones de base de datos

### 13.1 Regla fundamental

Una migración Flyway aplicada en un entorno persistente NO DEBE editarse. Las correcciones se realizan
mediante una nueva migración hacia delante. Flyway conserva versión y checksum precisamente para
detectar cambios.

### 13.2 Convención para trabajo paralelo

Adoptar versiones con timestamp UTC para nuevas migraciones:

```text
V20260804_171500__create_protocol_versions.sql
```

Esto reduce colisiones entre ramas. En la revisión se comprobarán unicidad, orden y dependencia. No se
renumerará una migración ya desplegada.

### 13.3 Expandir–migrar–contraer

Los cambios incompatibles se dividen:

1. **Expandir:** añadir tabla/columna nullable o estructura compatible.
2. **Migrar:** escribir ambos formatos, rellenar y verificar.
3. **Cambiar lectura:** activar el modelo nuevo mediante bandera.
4. **Contraer:** eliminar lo antiguo en una versión posterior.

La contracción nunca viajará en la primera PR si producción aún puede ejecutar una versión anterior.

### 13.4 Pruebas de migración

Cada migración se prueba:

- sobre base vacía ejecutando toda la historia;
- desde el esquema de la última versión liberada;
- con datos representativos;
- verificando constraints e índices;
- con downgrade de aplicación durante la ventana de compatibilidad, cuando proceda;
- midiendo bloqueos y duración para tablas grandes;
- validando que no aparecen datos sensibles en logs.

### 13.5 Reversión

La estrategia preferida es roll-forward. Para cambios destructivos debe existir copia verificada,
procedimiento operativo y criterio de aborto. «Flyway pasó» no demuestra que la aplicación pueda
volver a una versión anterior.

## 14. Contratos API y compatibilidad

- OpenAPI será el contrato REST versionado en el repositorio.
- Los DTO de entrada y salida no expondrán entidades JPA.
- Los errores tendrán `code`, `message`, `field`, `requirement` y `correlationId` cuando aplique.
- Añadir campos opcionales es preferible a cambiar significados existentes.
- Eliminar o renombrar requiere deprecación, periodo de compatibilidad y versión mayor cuando exista
  una API pública estable.
- Frontend y MCP consumirán casos de uso, no duplicarán reglas.
- Las pruebas de contrato impedirán que un cambio accidental rompa consumidores.

Mientras el producto permanezca en `0.y.z`, los cambios pueden ser más rápidos, pero toda ruptura se
documentará. Antes de `1.0.0` debe declararse con precisión qué API pública queda estabilizada.

## 15. Seguridad, privacidad y auditoría

Cada capacidad R3/R4 requiere un análisis breve de amenazas:

- activos y datos afectados;
- actores y permisos;
- abuso posible;
- frontera de confianza;
- entrada no confiable;
- información que no debe exponerse;
- registro necesario;
- respuesta ante incidente.

Pruebas mínimas:

- acceso horizontal e IDOR;
- escalada de rol;
- modificación de recursos congelados;
- repetición de comandos;
- inyección y contenido hostil en MCP;
- filtración por DTO, log o mensaje de error;
- autorización de exportaciones;
- conservación y eliminación conforme a estado.

La auditoría será append-only desde la aplicación y registrará actor, acción, objetivo, instante,
resultado y motivo, minimizando datos personales.

## 16. Observabilidad y despliegue

### 16.1 Observabilidad

Cada caso de uso crítico emitirá:

- log estructurado con `correlationId` y códigos estables;
- métrica de éxito, rechazo y error;
- duración;
- eventos de auditoría separados de logs técnicos;
- alerta sobre fallos repetidos o colas pendientes.

No se registrarán tokens, secuencias de asignación, consentimientos completos ni respuestas sensibles.

### 16.2 Entornos

```text
local -> CI efímero -> staging -> producción
```

Staging debe usar PostgreSQL, configuración equivalente y proveedores externos simulados o aislados.
No se usarán datos personales de producción sin anonimización y autorización.

### 16.3 Despliegue progresivo

Para R3/R4:

1. desplegar código compatible con bandera apagada;
2. ejecutar migración;
3. smoke test;
4. activar para usuarios internos o estudios de prueba;
5. observar métricas;
6. ampliar gradualmente;
7. retirar bandera cuando la capacidad sea estable.

### 16.4 Rollback

Cada release debe declarar:

- qué puede revertirse solo desplegando código anterior;
- qué migraciones siguen siendo compatibles;
- cómo desactivar la característica;
- cómo preservar datos ya creados;
- criterio de rollback;
- responsable operativo.

## 17. Control de versiones y ramas

### 17.1 Estrategia

Adoptar **GitHub Flow con trunk protegido** sobre la rama actual `master`:

- `master` es estable y desplegable;
- no se hacen pushes directos;
- las ramas son cortas y parten de `master` actualizado;
- todo cambio entra mediante pull request;
- la rama se elimina tras integrar;
- las características incompletas usan banderas, no ramas largas.

No se introduce una rama `develop`. Las ramas de release solo se crearán si existe una versión
mantenida en paralelo que necesite correcciones selectivas.

### 17.2 Nombres de rama

```text
feat/EPI-123-protocol-versioning
fix/EPI-248-allocation-lock-race
refactor/EPI-301-compliance-module-boundary
test/EPI-322-postgres-integration
docs/EPI-340-implementation-standard
chore/EPI-355-ci-frontend
spike/EPI-377-crossover-analysis
hotfix/EPI-401-oauth-discovery
```

Una rama representa una historia integrable, no una épica completa. Objetivo: menos de dos días de
divergencia. Si necesita más, debe dividirse o integrarse detrás de bandera.

### 17.3 Commits

Usar Conventional Commits:

```text
feat(protocol): freeze immutable protocol versions
fix(allocation): serialize slot consumption
test(compliance): cover non-applicable item rationale
docs(methodology): define SPIRIT implementation gates
```

El cuerpo explica **por qué** y las consecuencias, no repite el diff. Los cambios incompatibles usan
`BREAKING CHANGE:`. Cada commit debe compilar y representar una unidad coherente; no se mezclan
formateos masivos con cambios funcionales.

### 17.4 Pull requests

Toda PR debe incluir:

- problema y alcance;
- decisión metodológica o ADR;
- capturas/ejemplos si cambia UX;
- riesgo y seguridad;
- migraciones;
- pruebas ejecutadas y evidencias;
- compatibilidad;
- despliegue y rollback;
- banderas;
- documentación actualizada.

Revisión mínima:

- R0/R1: una aprobación técnica.
- R2: una aprobación del propietario del módulo.
- R3: aprobación técnica y metodológica.
- R4: técnica, metodológica y seguridad/privacidad.

Los autores no aprueban su propia PR. Conversaciones sin resolver bloquean el merge.

### 17.5 Estrategia de merge

Usar **squash merge** por defecto para que cada PR produzca un commit Conventional Commit limpio en
`master`. Se conservarán commits separados solo cuando representen una secuencia útil y revisada, por
ejemplo expansión y migración de datos claramente independientes.

## 18. Versiones y releases

### 18.1 Versionado del producto

Usar SemVer `MAJOR.MINOR.PATCH`:

- `MAJOR`: ruptura de API o comportamiento público estable;
- `MINOR`: capacidad compatible nueva;
- `PATCH`: corrección compatible.

Durante desarrollo inicial se mantendrá `0.y.z`; no obstante, los cambios incompatibles se
documentarán. Backend y frontend deberían compartir una versión de producto visible, aunque mantengan
artefactos de build independientes.

### 18.2 Versiones independientes que no deben confundirse

- versión del producto;
- versión de API;
- versión de esquema Flyway;
- versión de algoritmo de aleatorización;
- versión de protocolo científico;
- versión del catálogo SPIRIT/CONSORT;
- versión de una exportación o informe.

Cada una tiene semántica propia y debe viajar en la evidencia correspondiente.

### 18.3 Release

Una release exige:

- tag firmado `vX.Y.Z`;
- changelog generado y revisado;
- CI de release verde;
- artefactos identificables por commit;
- migraciones validadas;
- smoke test en staging;
- aprobación proporcional al riesgo;
- notas de compatibilidad y rollback.

No se modifica una release publicada; cualquier corrección produce una versión nueva, conforme a
SemVer.

## 19. Gobierno de decisiones

### 19.1 ADR

Crear `documentacion/adr/` con registros numerados:

```text
0001-monolito-modular.md
0002-versionado-protocolo.md
0003-motor-conformidad.md
0004-estrategia-migraciones.md
```

Cada ADR contiene contexto, decisión, alternativas, consecuencias, estado y fecha. Una decisión
superada no se borra: se marca como reemplazada.

### 19.2 Registros metodológicos

Una regla científica necesita, además:

- fuente y versión;
- interpretación adoptada;
- alcance;
- ejemplos;
- límites;
- responsable de revisión;
- fecha de próxima revisión.

### 19.3 CODEOWNERS

Definir propietarios al menos para:

- seguridad/autenticación;
- migraciones;
- protocolo y conformidad;
- aleatorización;
- análisis e informes;
- MCP;
- documentación metodológica.

CODEOWNERS activa revisiones; no elimina la responsabilidad colectiva.

## 20. Métricas de salud

Medir por release:

- tiempo desde apertura hasta merge;
- tamaño de PR y tiempo de revisión;
- porcentaje de PR con rollback definido;
- duración p50/p95 de CI;
- tasa de flakiness;
- defectos escapados por clase de riesgo;
- cobertura de código cambiado;
- mutation score de reglas críticas;
- tiempo de restauración;
- migraciones fallidas;
- banderas caducadas;
- discrepancias entre documentación y producto;
- falsos positivos/negativos del motor metodológico.

Las métricas sirven para mejorar el sistema, no para evaluar individualmente a desarrolladores.

## 21. Antipatrones prohibidos

- Microservicios antes de disponer de módulos internos estables.
- Reglas metodológicas en controladores, componentes React o prompts.
- Entidades JPA expuestas como contrato.
- Booleanos `isCompliant` sin evidencias y alcance.
- Ramas de varias semanas y merges masivos.
- Editar migraciones ya aplicadas.
- Aumentar timeouts para esconder pruebas inestables.
- Mockear la base de datos en pruebas de concurrencia.
- Duplicar validaciones divergentes en REST y MCP.
- Usar un porcentaje de cobertura como única puerta.
- Publicar «cumple SPIRIT/CONSORT» sin versión, ítems y revisión.
- Activar una característica R3 en producción sin bandera ni rollback.
- Refactorización de paquetes a gran escala mezclada con funcionalidad.
- Eventos para operaciones que necesitan consistencia síncrona.
- `NO_APLICA` automático ante falta de información.

## 22. Primer backlog de adopción

### P0 — Antes del siguiente bloque funcional

1. Estabilizar las dos pruebas frontend con timeout y medir su causa.
2. Medir y estabilizar la duración de la suite backend.
3. Añadir jobs frontend a GitHub Actions.
4. Proteger `master` y exigir checks.
5. Crear plantilla de PR y CODEOWNERS.
6. Adoptar nombres de migración con timestamp para nuevas migraciones.
7. Crear ADR 0001 sobre monolito modular.
8. Actualizar documentación del motor de aleatorización.

### P1 — Cimientos de la guía SPIRIT/CONSORT

1. Crear módulos `standards`, `protocol` y `compliance`.
2. Añadir prueba arquitectónica de dependencias.
3. Incorporar Testcontainers PostgreSQL.
4. Publicar OpenAPI para protocolo y evaluación.
5. Introducir banderas de característica.
6. Crear fixtures de ensayo paralelo 1:1.

### P2 — Primera capacidad vertical

Implementar «crear, revisar y congelar una versión mínima de protocolo» con:

- migración;
- agregado y máquina de estados;
- REST;
- interfaz;
- MCP de lectura;
- permisos;
- auditoría;
- pruebas PostgreSQL;
- E2E;
- exportación Markdown;
- documentación.

Esta capacidad será la plantilla para las siguientes. No se abrirán varios agregados nuevos antes de
validar que el proceso completo funciona.

## 23. Criterio de adopción del protocolo

Este estándar se considera adoptado cuando:

- `master` está protegida;
- backend y frontend son checks requeridos;
- existe al menos un ADR aceptado;
- una característica R3 ha recorrido Definition of Ready, pruebas, revisión, bandera, despliegue y
  retirada de bandera;
- una migración se ha probado sobre PostgreSQL desde cero y desde la release anterior;
- existe evidencia de revisión técnica y metodológica;
- las métricas básicas de CI y flakiness se registran.

## 24. Referencias de ingeniería

- [Spring Modulith — fundamentos y módulos de aplicación](https://docs.spring.io/spring-modulith/reference/fundamentals.html)
- [Spring Modulith — verificación de estructura](https://docs.spring.io/spring-modulith/reference/verification.html)
- [Spring Modulith — pruebas de módulos](https://docs.spring.io/spring-modulith/reference/testing.html)
- [GitHub Flow](https://docs.github.com/en/get-started/using-github/github-flow)
- [Conventional Commits 1.0.0](https://www.conventionalcommits.org/en/v1.0.0/)
- [Semantic Versioning 2.0.0](https://semver.org/)
- [Flyway — migraciones versionadas](https://documentation.red-gate.com/fd/versioned-migrations-273973333.html)
- [Flyway — trabajo con ramas y control de versiones](https://documentation.red-gate.com/flyway/flyway-concepts/version-control)
- [Testcontainers — Spring Boot y PostgreSQL](https://testcontainers.com/guides/testing-spring-boot-rest-api-using-testcontainers/)
- [OWASP Application Security Verification Standard](https://owasp.org/www-project-application-security-verification-standard/)

---

Este protocolo debe revisarse tras la primera capacidad vertical, antes de la primera release con
evaluación SPIRIT y siempre que cambien la arquitectura, el flujo de entrega o el nivel de riesgo del
producto.
