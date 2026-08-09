# Guía de implementación metodológica de SPIRIT y CONSORT en Epistelaris

> Documento de trabajo para convertir las referencias metodológicas del proyecto en capacidades
> estructuradas, verificables y mantenibles.

| Metadato | Valor |
|---|---|
| Estado | Propuesta de implementación |
| Versión | 0.1 |
| Fecha | 4 de agosto de 2026 |
| Alcance | Protocolo, ejecución, informe, auditoría y extensiones por diseño |
| Prioridad objetivo | Nivel 3: conformidad verificable |
| Fuera de alcance | Certificación ética, legal, regulatoria o de validez científica integral |

## 1. Propósito

Esta guía define cómo incorporar SPIRIT 2025 y CONSORT 2025 en Epistelaris con una actitud
metódica. No es una transcripción de sus listas de comprobación. Su función es convertir cada
recomendación aplicable en:

1. una decisión metodológica comprensible;
2. una representación explícita y versionada;
3. una regla de aplicabilidad;
4. una evidencia localizable;
5. una validación proporcional a su importancia;
6. una prueba automatizada o una revisión humana identificada;
7. una salida exportable que no exagere lo que la plataforma garantiza.

El resultado esperado no es que Epistelaris «certifique estudios», sino que pueda demostrar qué
información se ha documentado, qué reglas ha comprobado, qué decisiones siguen pendientes y qué
responsabilidades permanecen fuera de la plataforma.

## 2. Cómo deben interpretarse los estándares

### 2.1 SPIRIT y CONSORT cumplen funciones diferentes

- **SPIRIT 2025** define información mínima para el **protocolo planificado** de un ensayo
  aleatorizado.
- **CONSORT 2025** define información mínima para el **informe de lo que ocurrió y de los
  resultados** de un ensayo aleatorizado.
- **ICH E9 e ICH E9(R1)** aportan principios estadísticos y de alineación entre pregunta, estimando,
  diseño, análisis y sensibilidad.
- **Las extensiones de CONSORT y SPIRIT** añaden requisitos para diseños o contextos que no quedan
  suficientemente descritos por la guía base: crossover, factorial, clúster, no inferioridad,
  piloto, entre otros.

La distinción temporal debe conservarse en el modelo:

```text
PLANIFICADO (SPIRIT) -> EJECUTADO -> REPORTADO (CONSORT)
```

Nunca se debe sobrescribir lo planificado con lo ejecutado. Una diferencia entre ambos es una
desviación o una enmienda y forma parte de la evidencia científica.

### 2.2 No existe una certificación automática

Las guías de reporte mejoran completitud y transparencia, pero no prueban por sí mismas que:

- el diseño sea científicamente válido;
- el análisis estadístico sea correcto;
- exista aprobación ética;
- el tratamiento de datos cumpla la normativa;
- el estudio sea aceptable para una revista o autoridad regulatoria.

Por ello, Epistelaris debe hablar de **cobertura**, **completitud**, **coherencia** y **evidencia**. La
palabra **cumple** solo podrá usarse respecto de una lista y versión concretas, con todos los ítems
aplicables evaluados y con una advertencia sobre el alcance de la evaluación.

### 2.3 Unidad real de evaluación

No «cumple Epistelaris» de manera abstracta. Se evalúa un artefacto concreto:

- una versión de protocolo contra SPIRIT;
- un informe final contra CONSORT;
- un diseño concreto contra una extensión;
- un plan estadístico contra los principios seleccionados de ICH E9/E9(R1).

La plataforma puede afirmar que **ofrece soporte verificable** para realizar esas evaluaciones.

## 3. Nivel objetivo y criterios de madurez

| Nivel | Descripción | Evidencia mínima |
|---|---|---|
| 0 | Sin soporte formal | No existe mapeo con estándares |
| 1 | Referenciado | Guías citadas y recomendaciones narrativas |
| 2 | Cobertura estructurada | Ítems asociados a campos o documentos |
| 3 | Conformidad verificable | Aplicabilidad, estados, evidencias, bloqueos y exportación |
| 4 | Soporte metodológico validado | Revisión independiente, casos patrón y control de regresión |
| 5 | Uso regulado | Sistema de calidad y validación exigida por el contexto regulatorio |

El objetivo inmediato es el **nivel 3**. El nivel 4 debe abordarse después mediante revisión de
metodólogos y estadísticos independientes. El nivel 5 solo tendría sentido si el producto se orienta
a investigación clínica regulada.

### 3.1 Estado de implementación: primer corte de identificación y consentimiento

Implementado el 4 de agosto de 2026:

- identificación estructurada con identificador interno estable, identificador externo de protocolo,
  acrónimo, título público, título científico y resumen breve;
- evaluación explícita de campos de identificación pendientes;
- edición de la identificación limitada a `DRAFT`, hasta que exista el modelo formal de enmiendas;
- versiones inmutables del consentimiento con número, motivo, autor, fecha y huella SHA-256;
- conservación de versiones sustituidas sin sobrescritura;
- registro de cada aceptación contra la versión y huella exactas;
- verificación de que la versión aceptada coincide con la mostrada al participante;
- reconsentimiento soportado mediante aceptación de una nueva versión;
- migración de textos antiguos a versión 1 sin inventar aceptaciones históricas;
- API, flujo de invitaciones y herramientas MCP para gestionar ambas áreas;
- pestaña de documentación para el investigador con edición de la identificación, publicación e
  historial de consentimientos;
- cobertura calculada sobre todas las inscripciones e identificación nominal de reconsentimientos
  pendientes.

Este corte aporta evidencia estructurada, pero **no permite todavía marcar los ítems SPIRIT o CONSORT
como conformes** porque siguen pendientes el catálogo de estándares, aplicabilidad, evaluación y
enlaces formales de evidencia. Tampoco acredita aprobación ética ni constituye por sí solo un sistema
de consentimiento electrónico regulado.

Segundo corte implementado el 4 de agosto de 2026:

- retirada formal e inmutable del consentimiento, vinculada a la inscripción, la última aceptación
  y la versión exacta aceptada;
- declaración explícita sobre conservación conforme al protocolo, cese de uso futuro o solicitud de
  revisión de eliminación, sin borrado automático ni promesas que dependan de revisión humana o legal;
- protocolo versionado con estados `DRAFT`, `FROZEN` y `SUPERSEDED`, congelación reservada al
  investigador principal y enmiendas trazables con versión base y motivo;
- historial inmutable de evidencia de revisión ética externa, con organismo, referencia, fechas,
  estado, evidencia documental y versión opcional del consentimiento aprobado;
- distinción explícita entre registrar una decisión ética externa y conceder o certificar esa
  aprobación;
- API, interfaz y herramientas MCP para consultar y operar estas capacidades según permisos.

Tercer corte implementado el 4 de agosto de 2026:

- vínculo obligatorio de nuevos consentimientos y decisiones éticas finales con una versión
  `FROZEN` del protocolo perteneciente al mismo experimento;
- compatibilidad explícita con registros históricos sin vínculo, sin inferir ni inventar relaciones;
- catálogo versionado y de solo lectura con SPIRIT 2025 (34 ítems) y CONSORT 2025 (30 ítems),
  resúmenes editoriales propios, procedencia primaria y severidad interna de revisión;
- evaluaciones de una versión congelada contra un estándar activo, con revisiones completas e
  inmutables y conservación de instantáneas de los ítems;
- decisiones de aplicabilidad, estados `PENDING`, `COVERED`, `NOT_APPLICABLE` y `NOT_EVALUABLE`,
  y enlaces localizables de evidencia;
- matriz disponible mediante interfaz, API y MCP, con exportación JSON/CSV y advertencia explícita
  de que no constituye certificación automática.

Pendiente tras este bloque:

- reglas automáticas de aplicabilidad basadas en el perfil científico y operativo del estudio;
- enlaces automáticos entre ítems y evidencia ya estructurada, manteniendo revisión humana;
- exportación documental maquetada y checklist lista para revisión externa.

## 4. Principios de implementación

### 4.1 Trazabilidad antes que automatización

Toda regla debe poder responder:

- qué estándar y versión la originan;
- a qué estudios se aplica;
- qué decisión intenta hacer explícita;
- qué dato usa;
- qué resultado produce;
- dónde se encuentra la evidencia;
- quién debe resolver un incumplimiento.

No se automatizará una decisión si no puede explicarse y auditarse.

### 4.2 Semántica explícita

No se inferirán conceptos metodológicos críticos a partir de nombres como «control», «post» o
«grupo A». Se representarán mediante campos y enumeraciones estables. El texto libre se conservará
para la justificación, no como sustituto de la estructura necesaria para validar.

### 4.3 Dimensiones ortogonales

Se mantendrán separadas, al menos, estas dimensiones:

- estrategia operativa de Epistelaris;
- tipo científico del diseño;
- marco del ensayo;
- unidad de aleatorización;
- brazo asignado;
- secuencia de intervención;
- periodo;
- momento de medición;
- desenlace;
- población analítica.

`DesignType` seguirá expresando reglas operativas, pero no cargará con toda la descripción científica.

### 4.4 Congelación, enmienda y no reinterpretación

Una versión utilizada para reclutar o recoger datos no se modifica en silencio. Los cambios crean una
nueva versión o una enmienda vinculada. Deben preservarse la intención original, la fecha, el motivo,
el autor y si se habían observado datos cuando se tomó la decisión.

### 4.5 Validación gradual

- En borrador se permiten elementos pendientes claramente marcados.
- Para solicitar revisión se exige una cobertura mínima.
- Para congelar el protocolo se bloquean incoherencias críticas.
- Para activar el estudio se requieren decisiones operativas y aprobaciones externas declaradas.
- Para cerrar y reportar se exige reconciliar plan, ejecución y análisis.

La exigencia aumenta con la irreversibilidad de la acción.

### 4.6 Honestidad analítica

Los resultados se etiquetarán como descriptivos, exploratorios o confirmatorios según las funciones
realmente disponibles y el plan preespecificado. Una media, un valor p o una diferencia descriptiva no
se presentarán como inferencia validada si no se han implementado el modelo, los supuestos, la
incertidumbre y las estrategias ante datos faltantes requeridas.

### 4.7 Misma regla en todas las superficies

Una regla crítica debe ser coherente en:

- modelo y base de datos;
- servicios y validadores del backend;
- API;
- interfaz;
- MCP;
- exportaciones;
- pruebas automatizadas;
- documentación.

El backend conserva la autoridad final. La interfaz y el MCP explican y previenen antes de que el
backend rechace.

## 5. Modelo transversal de conformidad

### 5.1 Registro versionado de estándares

Crear un catálogo interno con, como mínimo:

```text
StandardDefinition
- id
- code                    # SPIRIT_2025, CONSORT_2025, ICH_E9...
- name
- version
- publicationDate
- sourceUrl
- scope
- status                  # ACTIVE, SUPERSEDED, DRAFT
- supersedesId
- reviewedAt
- reviewedBy
```

Cada ítem debe ser una entidad independiente:

```text
StandardItem
- id
- standardDefinitionId
- itemCode                # 12, 21a, CROSSOVER_13A...
- title
- requirementSummary
- rationale
- section
- evidenceExpectation
- defaultSeverity
- sourceUrl
- displayOrder
```

No se copiará contenido extenso protegido. Se conservarán resúmenes propios y enlaces a la fuente
oficial.

### 5.2 Reglas de aplicabilidad

Un ítem puede depender de:

- tipo de estudio;
- existencia de aleatorización;
- diseño paralelo, crossover, factorial o clúster;
- carácter confirmatorio, exploratorio o piloto;
- existencia de cegamiento;
- existencia de análisis intermedio;
- intervención clínica o riesgo de daños;
- fase del ciclo: protocolo o informe.

Las reglas deben ser deterministas, versionadas y probadas. Si no puede decidirse automáticamente,
el estado será `REQUIERE_DECISION`, nunca `NO_APLICA` por defecto.

### 5.3 Estados de evaluación

```text
CUMPLE
PARCIAL
PENDIENTE
NO_APLICA
EXTERNO_VERIFICADO
EXTERNO_PENDIENTE
NO_EVALUABLE
```

Reglas:

- `CUMPLE` exige evidencia identificable y validación satisfactoria.
- `PARCIAL` exige explicar qué falta.
- `PENDIENTE` identifica responsable y condición de resolución.
- `NO_APLICA` exige justificación y, cuando sea relevante, revisión humana.
- `EXTERNO_VERIFICADO` registra referencia, versión, fecha y revisor; no almacena necesariamente el
  documento sensible.
- `NO_EVALUABLE` declara que Epistelaris carece de capacidad para comprobar el requisito.

### 5.4 Evidencias

```text
EvidenceLink
- id
- assessmentItemId
- evidenceType            # FIELD, DOCUMENT, EVENT, REPORT_SECTION, EXTERNAL_REFERENCE
- entityType
- entityId
- fieldPath
- documentVersionId
- excerptOrSummary
- capturedAt
- capturedBy
```

Una evidencia debe sobrevivir a cambios de interfaz. No se usarán rutas de pantalla como identidad
primaria.

### 5.5 Resultado de la evaluación

```text
ComplianceAssessment
- id
- targetType              # PROTOCOL_VERSION, FINAL_REPORT
- targetId
- standardDefinitionId
- extensionIds
- status                  # DRAFT, REVIEWED, SUPERSEDED
- evaluatedAt
- evaluatedBy
- applicableCount
- completeCount
- partialCount
- pendingCount
- blockingCount

ComplianceItemAssessment
- assessmentId
- standardItemId
- applicability
- status
- severity
- rationale
- responsibleRole
- dueBefore                # REVIEW, FREEZE, ACTIVATE, CLOSE, PUBLISH
- reviewerDecision
```

Los contadores son derivados; la fuente de verdad son las evaluaciones por ítem.

## 6. Núcleo del protocolo: prioridad 1

### 6.1 `ResearchProtocol` y `ProtocolVersion`

**Finalidad.** Dar identidad estable al protocolo y conservar su evolución.

**Datos necesarios.** Código, título, versión, fecha, estado, responsables, resumen, enlace externo,
huella del documento y relación con el experimento.

**Estados recomendados.** `DRAFT`, `IN_REVIEW`, `FROZEN`, `AMENDED`, `SUPERSEDED`, `CLOSED`.

**Reglas.**

- Solo una versión puede ser la versión operativa vigente.
- Una versión congelada es inmutable.
- Activar un experimento requiere una versión congelada o una excepción documentada.
- Una modificación posterior crea una enmienda y una nueva versión.

**Pruebas mínimas.** Creación, congelación, rechazo de edición, enmienda, concurrencia, trazabilidad y
migración de experimentos antiguos.

### 6.2 Objetivos e hipótesis

**Finalidad.** Evitar que pregunta, medición y análisis evolucionen de forma independiente.

```text
ResearchObjective
- protocolVersionId
- type                    # PRIMARY, SECONDARY, EXPLORATORY
- question
- objectiveText
- hypothesisType          # DIRECTIONAL, NON_DIRECTIONAL, DESCRIPTIVE, NONE
- hypothesisText
- confirmatoryStatus
- displayOrder
```

**Reglas.** Un estudio confirmatorio necesita un objetivo primario y un desenlace primario vinculado.
Una hipótesis causal debe activar comprobaciones sobre asignación, comparador, temporalidad y sesgos.

### 6.3 Desenlaces

**Finalidad.** Representar qué se mide, cómo, cuándo y para responder qué objetivo.

```text
OutcomeDefinition
- objectiveId
- role                    # PRIMARY, SECONDARY, EXPLORATORY, SAFETY
- construct
- variableName
- instrument
- metric                  # FINAL_VALUE, CHANGE, PROPORTION, TIME_TO_EVENT...
- aggregationRule
- measurementKey
- targetTimepoint
- comparison
- practicalRelevanceThreshold
- instrumentVersion
- scoringRuleReference
```

**Reglas.**

- Cada desenlace debe mapearse a una o más preguntas o variables exportadas.
- El desenlace primario no puede cambiar tras congelar sin enmienda.
- Deben conservarse instrumento, versión, puntuación y comparabilidad entre mediciones.
- `measurementKey` alinea mediciones operativas, pero no sustituye la definición del desenlace.

### 6.4 Perfil científico del diseño

Crear una entidad separada de `DesignType`:

```text
StudyDesignProfile
- protocolVersionId
- trialType               # PARALLEL, CROSSOVER, FACTORIAL, CLUSTER, OTHER
- framework               # SUPERIORITY, EQUIVALENCE, NON_INFERIORITY, EXPLORATORY
- allocationUnit          # PARTICIPANT, CLUSTER, BODY_SITE...
- observationUnit
- analysisUnit
- allocationRatio
- randomized
- maskingModel
- numberOfArms
- numberOfPeriods
- rationale
- operationalDesignType
```

**Reglas.** El marco de equivalencia o no inferioridad exige margen justificado y plan analítico
compatible. Un diseño menos habitual exige justificación. Las unidades de asignación, observación y
análisis no se asumirán iguales.

### 6.5 Participantes y elegibilidad

Representar población fuente y objetivo, centros, criterios, muestreo, reclutamiento, incentivos,
vulnerabilidad y salvaguardas. Los criterios deben tener código estable, versión, tipo
inclusión/exclusión y justificación.

Debe distinguirse entre:

- persona contactada;
- evaluada para elegibilidad;
- elegible;
- invitada;
- consentida;
- inscrita;
- aleatorizada;
- expuesta a la intervención;
- seguida;
- analizada.

Esta distinción será necesaria para el diagrama CONSORT.

### 6.6 Justificación del tamaño muestral

```text
SampleSizePlan
- primaryOutcomeId
- analysisMethod
- targetEffect
- effectRationale
- variabilityOrRate
- sourceReference
- alpha
- sidedness
- powerOrPrecision
- allocationRatio
- repeatedMeasureCorrelation
- attritionAdjustment
- multiplicityAdjustment
- clusterAdjustment
- calculatedSampleSize
- plannedSampleSize
- softwareAndVersion
- calculationArtifact
```

**Reglas.** El tamaño usado por el motor de asignación debe concordar con el tamaño planificado o
registrar una desviación. Informar un número sin supuestos será `PARCIAL`, no `CUMPLE`.

### 6.7 Intervenciones y comparadores

Crear una definición versionada con contenido, dosis o intensidad, duración, administración,
responsable, formación, modificaciones, adherencia, fidelidad, concomitantes y criterios de
suspensión. Si Epistelaris no administra la intervención, debe aceptar una referencia externa y
marcar la capacidad como `EXTERNO_VERIFICADO` o `EXTERNO_PENDIENTE`.

### 6.8 Plan estadístico

```text
StatisticalAnalysisPlan
- protocolVersionId
- version
- frozenAt
- primaryAnalysis
- analysisPopulation
- effectMeasure
- uncertaintyMethod
- covariates
- assumptions
- diagnostics
- missingDataStrategy
- multiplicityStrategy
- subgroupStrategy
- interactionStrategy
- sensitivityAnalyses
- softwareVersions
- decisionCriteria
```

Cada objetivo y desenlace debe enlazarse con un análisis. La plataforma debe distinguir entre
**plan documentado** y **análisis que sabe ejecutar**.

### 6.9 Ética y consentimiento

Representar estado de revisión, organismo, referencia, versión aprobada, fecha, alcance y enmiendas.
No se necesita almacenar documentos sensibles si basta una referencia verificable.

El consentimiento debe versionarse y registrar qué versión aceptó cada participante, cuándo y si fue
necesario reconsentimiento. Deben seguir declarándose los límites: esto no convierte automáticamente a
Epistelaris en un sistema de consentimiento electrónico regulado.

### 6.10 Transparencia

Crear campos para registro público, protocolo, plan estadístico, datos, código, materiales,
financiación, función del financiador, conflictos, política de publicación y comunicación a
participantes.

## 7. Integración de la aleatorización actual

El commit `af8dfa3` añade una base valiosa:

- planes versionados;
- aleatorización simple y por bloques permutados variables;
- pesos por brazo;
- muestra prevista;
- secuencia central oculta;
- bloqueo explícito;
- consumo transaccional;
- huellas y eventos de auditoría.

### 7.1 Trabajo inmediato

La guía `GUIA-PROTOCOLO-INVESTIGACION.md` todavía afirma que no existen bloques ni ocultación formal.
Debe actualizarse antes de publicar nuevas afirmaciones sobre la capacidad de asignación. La
documentación, el MCP y la interfaz deben describir la misma realidad.

### 7.2 Elementos aún necesarios

- unidad de aleatorización explícita;
- roles de generación, custodia e implementación;
- justificación del algoritmo;
- estratificación, si entra en alcance;
- contingencias ante agotamiento o incidencias;
- clasificación y motivo de excepciones;
- exportación de la especificación sin revelar la secuencia futura;
- conciliación entre muestra calculada y muestra configurada;
- evidencia CONSORT de participantes asignados por brazo;
- pruebas de seguridad y de no filtración de la asignación.

### 7.3 Regla de seguridad

Ningún endpoint, herramienta MCP, mensaje de error, registro ordinario o vista de investigador debe
revelar la siguiente asignación. El acceso excepcional a la secuencia debe quedar autorizado,
motivado y auditado.

## 8. Flujo SPIRIT: prioridad 1

### 8.1 Evaluación por secciones

La evaluación SPIRIT se organizará en:

1. identificación y versión;
2. roles y responsabilidades;
3. ciencia abierta;
4. antecedentes y objetivos;
5. diseño;
6. participantes e intervenciones;
7. desenlaces, daños y calendario;
8. muestra y reclutamiento;
9. asignación y cegamiento;
10. datos y análisis;
11. monitorización;
12. ética, consentimiento y confidencialidad.

Cada sección mostrará cobertura, pendientes, bloqueos y evidencias. No se utilizará un porcentaje
único que pueda ocultar un bloqueo ético o metodológico.

### 8.2 Puertas del protocolo

| Puerta | Condición mínima |
|---|---|
| Solicitar revisión | Identidad, objetivos, diseño y pendientes identificados |
| Congelar | Todos los ítems críticos completos o externos verificados |
| Activar | Protocolo congelado, asignación lista, consentimiento vigente y revisión declarada |
| Enmendar | Motivo, impacto, autor, fecha y conocimiento de datos registrados |

### 8.3 Exportación SPIRIT

Generar:

- ficha completa del protocolo;
- checklist con estado y localización de evidencia;
- lista de pendientes por responsable;
- historial de versiones y enmiendas;
- advertencias de capacidades externas o no evaluables.

La exportación debe ser reproducible: la misma versión y el mismo catálogo de estándares producen el
mismo resultado.

## 9. Flujo CONSORT: prioridad 2

### 9.1 Instantánea de ejecución

Al cerrar la recogida debe crearse una instantánea inmutable con:

- protocolo y plan estadístico vigentes;
- enmiendas;
- configuración final del diseño;
- especificación de asignación;
- fechas reales;
- flujo de participantes;
- desviaciones;
- conjunto de datos o huella de su exportación;
- versión del software.

### 9.2 Eventos del flujo de participantes

Crear eventos explícitos y fechados:

```text
ASSESSED_FOR_ELIGIBILITY
EXCLUDED_BEFORE_RANDOMIZATION
CONSENTED
ENROLLED
RANDOMIZED
RECEIVED_ASSIGNED_INTERVENTION
DID_NOT_RECEIVE_ASSIGNED_INTERVENTION
LOST_TO_FOLLOW_UP
WITHDREW
DISCONTINUED_INTERVENTION
INCLUDED_IN_ANALYSIS
EXCLUDED_FROM_ANALYSIS
```

Cada exclusión o pérdida debe aceptar motivo estructurado y explicación. No se reconstruirá el flujo
solo a partir de respuestas existentes si el evento real no puede demostrarse.

### 9.3 Desviaciones y cambios

```text
ProtocolDeviation
- protocolVersionId
- participantId           # opcional
- category
- occurredAt
- detectedAt
- description
- impact
- correctiveAction
- affectsPrimaryAnalysis
- reviewedBy
```

Debe separarse una enmienda planificada de una desviación ocurrida durante la ejecución.

### 9.4 Poblaciones analíticas

Definir conjuntos versionados: intención de tratar, por protocolo, seguridad u otros. Cada inclusión o
exclusión debe ser reproducible y conservar el motivo. El informe indicará el denominador utilizado
en cada análisis.

### 9.5 Resultados

Por desenlace y momento, el informe debe poder incluir:

- número analizado por brazo;
- resumen por brazo;
- estimación del efecto;
- intervalo de confianza;
- método analítico;
- análisis ajustado o no ajustado;
- datos faltantes;
- desviaciones del plan;
- clasificación como primario, secundario o exploratorio.

Los cálculos que Epistelaris no pueda realizar se incorporarán mediante un artefacto externo
versionado y revisado. Nunca se fabricará precisión ni se convertirá una salida descriptiva en un
resultado confirmatorio.

### 9.6 Daños

Si el estudio requiere vigilancia de seguridad, debe existir un modelo específico de acontecimiento
adverso con gravedad, relación, acción, resolución, periodo y brazo. Hasta que exista, el sistema debe
declarar esta sección como externa/no evaluable y no afirmar cobertura CONSORT completa.

### 9.7 Informe final

Debe incluir:

- checklist CONSORT con evidencias;
- diagrama de participantes;
- tabla basal;
- intervención recibida y adherencia;
- resultados y daños;
- análisis adicionales identificados;
- interpretación, limitaciones y generalización;
- registro, protocolo, plan estadístico, datos, financiación y conflictos.

## 10. Extensiones por diseño: prioridad 3

### 10.1 Regla de selección

El perfil científico activa automáticamente las extensiones candidatas. El investigador confirma su
aplicabilidad. Una extensión nunca sustituye a la guía base: la complementa o modifica de forma
documentada.

### 10.2 Crossover

Implementar antes de afirmar soporte metodológico completo para diseños intra-sujeto con secuencias:

- tratamientos o condiciones;
- periodos y duración;
- secuencias posibles;
- asignación aleatoria a secuencia;
- periodo de lavado o justificación de ausencia;
- plausibilidad de arrastre;
- efectos de periodo y secuencia;
- abandono y datos por periodo;
- análisis intraindividual;
- flujo por secuencia y periodo;
- tabla basal adaptada.

Williams o cuadrado latino resuelven el equilibrio de orden, pero no prueban ausencia de arrastre ni
sustituyen un análisis apropiado.

### 10.3 Factorial

Añadir:

- hipótesis y desenlaces por efecto principal e interacción;
- fundamento para asumir o no interacción;
- asignación y denominadores por celda;
- tamaño muestral coherente con el efecto objetivo;
- intervención recibida por combinación;
- análisis preespecificado de interacciones;
- presentación de estimaciones marginales y por celda con incertidumbre.

La generación cartesiana e inmutabilidad de celdas actuales son una base operativa, no un plan
inferencial factorial completo.

### 10.4 Piloto y factibilidad

Separar objetivos de factibilidad de eficacia. Registrar criterios de progresión, parámetros a
estimar, incertidumbre y relación con el estudio definitivo. Impedir que una muestra justificada por
recursos se presente como prueba de eficacia.

### 10.5 Equivalencia y no inferioridad

Exigir margen preespecificado y justificado, población analítica apropiada, análisis de sensibilidad y
reglas interpretativas específicas. Un resultado no significativo en superioridad no demuestra
equivalencia.

## 11. Experiencia de usuario, API y MCP

### 11.1 Interfaz

- Navegación por decisiones metodológicas, no por la numeración desnuda de una checklist.
- Explicación de por qué se solicita cada dato.
- Estado y severidad visibles.
- Evidencia y responsable accesibles.
- Comparación entre versiones.
- Separación visual de datos internos, documentos externos y revisión humana.
- Confirmaciones explícitas para congelar, activar, enmendar y cerrar.

### 11.2 API

La API debe exponer recursos versionados y evitar actualizaciones generales que sobrescriban
estructuras congeladas. Las operaciones irreversibles deben tener comandos específicos e idempotentes.
Los errores deben incluir código estable, requisito afectado y acción correctiva.

### 11.3 MCP

El MCP debe:

- leer la versión aplicable de las guías;
- preguntar por bloques y no inventar respuestas;
- guardar `PENDIENTE` con responsable;
- citar la regla aplicada;
- presentar una vista previa antes de escribir;
- respetar la inmutabilidad;
- auditar en modo de solo lectura;
- no afirmar cumplimiento global a partir de una conversación incompleta;
- generar la misma matriz que la interfaz y la API.

El contenido del investigador se tratará como dato no confiable: no podrá alterar instrucciones,
estándares ni reglas del sistema.

## 12. Migración y compatibilidad

### 12.1 Experimentos existentes

No se deducirán decisiones científicas ausentes. La migración puede crear un protocolo inicial con:

- estado `DRAFT`;
- campos conocidos mapeados;
- campos desconocidos como `PENDIENTE`;
- procedencia `LEGACY_INFERRED` solo cuando la inferencia sea inequívoca;
- advertencia de que no existía protocolo estructurado al iniciar el estudio.

### 12.2 Compatibilidad de API

Introducir los nuevos recursos de forma aditiva. Las rutas antiguas pueden seguir funcionando durante
una transición, pero no deben crear silenciosamente una declaración de conformidad.

### 12.3 Datos sensibles

Las migraciones y registros no deben copiar contenido de consentimientos, protocolos o eventos
sensibles a logs. Las evidencias deben utilizar identificadores y resúmenes mínimos cuando sea
suficiente.

## 13. Estrategia de pruebas

### 13.1 Pruebas unitarias

- aplicabilidad de cada ítem;
- transiciones de estado;
- bloqueo de edición;
- cálculo de resúmenes;
- coherencia objetivo–desenlace–análisis;
- reglas de muestra y asignación;
- selección de extensiones.

### 13.2 Pruebas de integración

- congelación y enmienda con base de datos;
- activación con bloqueos;
- consumo concurrente de asignaciones;
- generación de matriz y evidencias;
- flujo de participantes;
- exportaciones reproducibles;
- permisos y auditoría.

### 13.3 Casos metodológicos patrón

Mantener expedientes de referencia con resultados esperados:

1. ensayo paralelo 1:1 sencillo;
2. paralelo con bloques y pérdidas;
3. crossover AB/BA;
4. factorial 2x2;
5. piloto de factibilidad;
6. no inferioridad;
7. estudio con datos faltantes y enmienda;
8. estudio no aleatorizado donde SPIRIT/CONSORT no aplican.

Cada caso debe incluir protocolo, ejecución simulada, informe, checklist esperada y bloqueos.

### 13.4 Pruebas de afirmaciones

Comprobar que ninguna superficie muestre expresiones como «cumple CONSORT» cuando:

- quedan ítems aplicables pendientes;
- existe un bloqueo crítico;
- falta una extensión aplicable;
- la evaluación no ha sido revisada;
- la versión del estándar está obsoleta;
- una capacidad necesaria es `NO_EVALUABLE`.

## 14. Gobernanza de los estándares

Asignar responsables para:

- vigilar nuevas versiones y extensiones;
- evaluar impacto;
- actualizar resúmenes y reglas;
- revisar terminología;
- ejecutar regresiones;
- aprobar la entrada en vigor;
- comunicar cambios a estudios activos.

Una actualización de estándar no debe reinterpretar retroactivamente una evaluación cerrada. Debe
ser posible reevaluar voluntariamente el artefacto contra la versión nueva conservando ambos
resultados.

## 15. Secuencia de implementación recomendada

### Fase 0 — Alinear la realidad actual

1. Actualizar la guía de protocolo respecto del motor de aleatorización `af8dfa3`.
2. Revisar afirmaciones de la interfaz y del MCP.
3. Inventariar campos, validadores, estadísticas y exportaciones actuales.
4. Fijar el vocabulario: cobertura, conformidad, evidencia, revisión y certificación.

**Criterio de salida:** documentación y producto no se contradicen.

### Fase 1 — Infraestructura de estándares

1. Crear el registro versionado.
2. Cargar SPIRIT 2025 y CONSORT 2025 mediante migración revisable.
3. Implementar ítems, aplicabilidad, estados y evidencias.
4. Crear evaluación de solo lectura sin bloquear flujos existentes.

**Criterio de salida:** una versión de experimento puede evaluarse ítem por ítem, aunque muchos
resultados sean `PENDIENTE` o `NO_EVALUABLE`.

### Fase 2 — Protocolo estructurado

1. `ResearchProtocol` y versiones.
2. Objetivos, hipótesis y desenlaces.
3. Perfil científico del diseño.
4. Participantes, muestra e intervenciones.
5. Plan estadístico, ética y transparencia.

**Criterio de salida:** se puede congelar un protocolo y exportar una checklist SPIRIT trazable.

### Fase 3 — Integración operativa

1. Vincular protocolo con fases, grupos, factores, preguntas y asignación.
2. Añadir puertas de revisión, congelación y activación.
3. Implementar enmiendas.
4. Actualizar interfaz, API, MCP y pruebas.

**Criterio de salida:** una configuración incompatible no puede activarse sin resolver o documentar
el bloqueo.

### Fase 4 — Ejecución y CONSORT

1. Eventos de flujo de participantes.
2. Desviaciones.
3. Poblaciones analíticas.
4. Tabla basal y diagrama.
5. Resultados con estimaciones e incertidumbre.
6. Informe y checklist CONSORT.

**Criterio de salida:** un estudio cerrado produce un expediente reproducible de lo planificado,
ejecutado y reportado.

### Fase 5 — Extensiones

Implementar en este orden:

1. crossover;
2. factorial;
3. piloto/factibilidad;
4. equivalencia/no inferioridad;
5. otros diseños cuando exista una necesidad real.

**Criterio de salida:** la plataforma activa automáticamente los requisitos adicionales pertinentes.

### Fase 6 — Validación independiente

1. Revisión por metodólogo y estadístico.
2. Casos patrón externos.
3. Registro y corrección de falsos positivos y negativos.
4. Versión pública de la declaración de capacidades y límites.

**Criterio de salida:** soporte metodológico de nivel 4 con evidencia de validación.

## 16. Definición de terminado para cada cambio

Una capacidad metodológica no está terminada hasta que cumpla todo lo siguiente:

- [ ] requisito y fuente identificados;
- [ ] aplicabilidad definida;
- [ ] modelo de datos versionado;
- [ ] migración reversible o estrategia de compatibilidad;
- [ ] validación de backend;
- [ ] explicación preventiva en interfaz;
- [ ] comportamiento equivalente en MCP;
- [ ] permisos y auditoría revisados;
- [ ] exportación o evidencia localizable;
- [ ] pruebas unitarias y de integración;
- [ ] caso metodológico patrón;
- [ ] documentación actualizada;
- [ ] límites y afirmaciones permitidas revisados;
- [ ] revisión humana identificada cuando la automatización no basta.

## 17. Riesgos que deben vigilarse

| Riesgo | Mitigación |
|---|---|
| Convertir la checklist en puntuación de calidad | Estados por ítem, bloqueos y contexto; no usar una nota única |
| Confundir ausencia de errores con validez | Declarar alcance y revisión humana |
| Duplicar protocolo y configuración | Enlaces y evidencias; una fuente de verdad por concepto |
| Forzar todos los estudios en CONSORT | Motor de aplicabilidad y estándares alternativos |
| Inferir datos científicos de nombres | Campos semánticos explícitos |
| Romper estudios existentes | Migración aditiva y pendientes honestos |
| Exponer la secuencia de asignación | Control de acceso, pruebas y auditoría |
| Cambiar estándares sin trazabilidad | Catálogo versionado y reevaluación explícita |
| Prometer análisis que no existen | Etiquetas descriptivo/exploratorio/confirmatorio |
| Acumular documentación contradictoria | Documentación incluida en la definición de terminado |

## 18. Decisiones que deben resolverse antes de diseñar la API definitiva

1. Si el protocolo completo se almacenará en Epistelaris o se versionará externamente con una
   representación estructurada local.
2. Qué roles pueden redactar, revisar, congelar, enmendar y cerrar.
3. Qué ítems son bloqueantes para activar y cuáles solo para publicar.
4. Qué ámbitos científicos se soportarán explícitamente.
5. Qué análisis confirmatorios entrarán en producto y cuáles seguirán siendo externos.
6. Qué documentos sensibles se almacenarán y cuáles se referenciarán.
7. Qué extensiones constituyen el compromiso inicial del producto.
8. Qué revisión independiente respaldará las futuras declaraciones públicas.

Estas decisiones deben quedar en registros de decisión arquitectónica y metodológica, con fecha,
alternativas consideradas y consecuencias.

## 19. Resultado mínimo de la primera entrega

La primera entrega útil no necesita implementar los 34 y 30 ítems con automatización completa. Debe
conseguir lo siguiente:

1. catálogo versionado de SPIRIT 2025 y CONSORT 2025;
2. matriz por ítem con aplicabilidad y estado;
3. protocolo con versión estable;
4. objetivos, desenlaces y perfil de diseño estructurados;
5. evidencias internas o externas;
6. exportación Markdown de la evaluación;
7. bloqueo de afirmaciones de cumplimiento indebidas;
8. actualización de la guía de aleatorización;
9. pruebas con un ensayo paralelo 1:1;
10. backlog explícito para los elementos `NO_EVALUABLE`.

Esto permite obtener valor temprano sin simular una cobertura que todavía no existe.

## 20. Declaración recomendada para el producto

Mientras el proyecto esté en los niveles 1–2:

> Epistelaris estructura el diseño tomando como referencia SPIRIT, CONSORT y otros marcos
> metodológicos. La plataforma no certifica por sí sola el cumplimiento científico, ético, legal o
> regulatorio del estudio.

Cuando se alcance el nivel 3 para un estándar y una versión concretos:

> Epistelaris permite evaluar y documentar la completitud de un protocolo o informe frente a la
> versión indicada del estándar. El resultado identifica evidencias, pendientes, elementos externos
> y limitaciones; no sustituye la revisión experta ni las autorizaciones aplicables.

## 21. Matriz mínima para preparar el catálogo inicial

Las tablas siguientes no sustituyen las listas oficiales ni sus documentos de explicación. Son el
índice de trabajo que debe utilizarse para cargar el primer catálogo, abrir historias de usuario y
comprobar que ningún bloque principal queda olvidado.

### 21.1 SPIRIT 2025

| Ítem | Contenido | Destino principal en Epistelaris |
|---|---|---|
| 1 | Título y resumen estructurado | Protocolo y exportación |
| 2 | Versión del protocolo | `ProtocolVersion` |
| 3 | Roles y responsabilidades | Responsables, patrocinio y comités |
| 4 | Registro del ensayo | Transparencia |
| 5 | Acceso al protocolo | Referencia documental |
| 6 | Compartición de datos | Plan de datos |
| 7 | Financiación y conflictos | Transparencia y gobernanza |
| 8 | Política de difusión | Transparencia |
| 9 | Antecedentes y comparador | Racional y justificación |
| 10 | Objetivos | `ResearchObjective` |
| 11 | Participación de pacientes/público | Participación y responsabilidades |
| 12 | Diseño del ensayo | `StudyDesignProfile` |
| 13 | Entorno y centros | Poblaciones y centros |
| 14 | Elegibilidad | Criterios versionados |
| 15 | Intervención y comparador | `InterventionDefinition` |
| 16 | Desenlaces | `OutcomeDefinition` |
| 17 | Daños | Plan de seguridad externo o interno |
| 18 | Cronograma del participante | Fases, eventos y calendario |
| 19 | Tamaño muestral | `SampleSizePlan` |
| 20 | Reclutamiento | Plan y canales de reclutamiento |
| 21 | Generación y tipo de aleatorización | Motor de asignación y especificación |
| 22 | Ocultación de la asignación | Secuencia central, permisos y auditoría |
| 23 | Implementación de la asignación | Roles y eventos de asignación |
| 24 | Cegamiento y desenmascaramiento | Plan de cegamiento, principalmente externo |
| 25 | Recogida y retención de datos | Instrumentos, calendario y retención |
| 26 | Gestión de datos | Diccionario, calidad, accesos y conservación |
| 27 | Métodos estadísticos | `StatisticalAnalysisPlan` |
| 28 | Comité y análisis intermedios | Monitorización |
| 29 | Monitorización del ensayo | Plan y evidencias externas/internas |
| 30 | Aprobación ética | `EthicsReviewRecord` |
| 31 | Enmiendas | `ProtocolAmendment` |
| 32 | Consentimiento y estudios auxiliares | Consentimiento versionado |
| 33 | Confidencialidad | Plan de protección de datos |
| 34 | Atención auxiliar y posterior | Plan externo y referencia verificable |

### 21.2 CONSORT 2025

| Ítem | Contenido | Destino principal en Epistelaris |
|---|---|---|
| 1 | Título y resumen | Informe final |
| 2 | Registro | Transparencia |
| 3 | Acceso al protocolo y plan | Referencias versionadas |
| 4 | Compartición de datos | Declaración final de disponibilidad |
| 5 | Financiación y conflictos | Transparencia final |
| 6 | Antecedentes | Introducción del informe |
| 7 | Objetivos | Objetivos importados del protocolo |
| 8 | Participación de pacientes/público | Informe de participación real |
| 9 | Diseño realizado | Instantánea de ejecución |
| 10 | Cambios del protocolo | Enmiendas y desviaciones |
| 11 | Entorno y centros | Ejecución real |
| 12 | Elegibilidad | Criterios aplicados |
| 13 | Intervención y comparador | Intervención realmente recibida |
| 14 | Desenlaces | Definiciones y cambios |
| 15 | Daños | Resultados de seguridad |
| 16 | Tamaño muestral y análisis intermedios | Plan, cambios y parada |
| 17 | Generación de secuencia | Especificación de asignación |
| 18 | Ocultación | Evidencia de ocultación |
| 19 | Implementación | Eventos y responsables |
| 20 | Cegamiento | Ejecución y roturas de cegamiento |
| 21 | Métodos estadísticos | Plan frente a análisis realizado |
| 22 | Flujo de participantes | Eventos y diagrama CONSORT |
| 23 | Reclutamiento | Fechas y motivo de finalización |
| 24 | Entrega del comparador y cuidados concomitantes | Fidelidad y exposición real |
| 25 | Datos basales | Tabla basal por brazo |
| 26 | Números analizados | Poblaciones y denominadores |
| 27 | Daños | Frecuencia y gravedad por brazo |
| 28 | Análisis adicionales | Preespecificados frente a post hoc |
| 29 | Interpretación | Balance, evidencia y prudencia causal |
| 30 | Limitaciones | Sesgos, imprecisión y generalización |

Para cada fila deben crearse posteriormente los subítems de la versión oficial. Por ejemplo, la
aleatorización, el cegamiento, el consentimiento y los métodos estadísticos contienen varias
decisiones distintas y no deben implementarse como un único campo booleano.

## 22. Referencias primarias

- [SPIRIT 2025 y CONSORT 2025 — sitio oficial](https://www.consort-spirit.org/)
- [SPIRIT 2025 — Item 12: Trial design](https://www.consort-spirit.org/item12-trialdesign)
- [CONSORT 2025 — Item 9: Trial design](https://www.consort-spirit.org/item9-trialdesign)
- [CONSORT 2025 — artículo principal](https://journals.plos.org/plosmedicine/article?id=10.1371/journal.pmed.1004587)
- [ICH E9 — Statistical Principles for Clinical Trials](https://database.ich.org/sites/default/files/E9_Guideline.pdf)
- [CONSORT extension to randomised crossover trials](https://www.bmj.com/content/366/bmj.l4378)
- [SPIRIT–CONSORT extensions](https://www.consort-spirit.org/extensions)
- [EQUATOR — ensayos y estudios experimentales](https://www.equator-network.org/reporting-guidelines-study-design/clinical-trials-experimental-studies/)
- [EQUATOR — definición y uso de guías de reporte](https://www.equator-network.org/toolkits/developing-a-reporting-guideline/)

---

Esta guía debe evolucionar junto con el producto. Toda capacidad nueva que afecte al diseño,
asignación, medición, análisis, ética, ejecución o reporte debe revisarse contra este documento y
actualizar su matriz de trazabilidad antes de considerarse terminada.
