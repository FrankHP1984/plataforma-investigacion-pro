# Guía para diseñar un protocolo de investigación riguroso

## 1. Propósito, alcance y límites

Esta guía es conocimiento operativo para el asistente conectado a Epistelaris. Su objetivo es
convertir una idea de investigación con participantes humanos en un plan explícito, evaluable y
reproducible **antes** de crear el experimento en la plataforma.

Se aplica principalmente a estudios cuantitativos experimentales y observacionales compatibles con
los siete diseños de Epistelaris: entre-sujetos, intra-sujetos, mixto, factorial 2×2,
pretest-postest, longitudinal y transversal. No sustituye:

- la revisión de un comité de ética;
- el asesoramiento estadístico, jurídico o clínico especializado;
- un protocolo regulatorio, un cuaderno de recogida de datos clínicos o un sistema de vigilancia de
  acontecimientos adversos;
- la guía específica exigida por la disciplina, institución, financiador, revista o país.

Las guías de reporte ayudan a no omitir información, pero no certifican por sí solas la calidad del
diseño. En particular, STROBE es una guía de comunicación de estudios observacionales, no una escala
de calidad ni una receta causal. El asistente debe decir siempre qué recomendación está aplicando y
qué limitaciones permanecen.

## 2. Estándares de referencia y cómo usarlos

La estructura de esta guía sintetiza, sin reproducir literalmente sus listas, los siguientes marcos:

- **SPIRIT 2025**: contenido mínimo del protocolo de un ensayo aleatorizado. Es la referencia para
  planificar objetivos, desenlaces, intervenciones, asignación, cegamiento, muestra, análisis,
  seguimiento, ética y difusión.
- **CONSORT 2025**: reporte transparente de ensayos aleatorizados. Obliga a poder reconstruir el flujo
  de participantes, la asignación, las desviaciones, los datos faltantes, los daños y los análisis.
- **STROBE**: reporte de estudios observacionales, incluidos transversales y cohortes. Aporta
  elegibilidad, selección, variables, confusión, sesgos, tamaño, datos faltantes y generalización.
- **APA JARS–Quant**: transparencia general para investigación cuantitativa; separación entre
  hipótesis y análisis primarios, secundarios y exploratorios, características de participantes,
  psicometría, diagnósticos y estrategia analítica.
- **Declaración de Helsinki 2024**: principios éticos para investigación médica con participantes
  humanos. Se usa como referencia de máximos éticos; su aplicabilidad formal depende del estudio.
- **NIH Rigor and Reproducibility**: diseño robusto, control de sesgos, consideración de variables
  relevantes, autenticación de recursos y transparencia.
- **OSF Preregistration**: decisiones de hipótesis, variables, exclusiones, modelos, contingencias y
  criterios interpretativos fijadas antes de observar los datos.
- **ICH E9(R1)**: alineación entre objetivo, efecto que se quiere estimar, acontecimientos posteriores
  a la asignación, análisis principal y análisis de sensibilidad. Es especialmente relevante en
  ensayos clínicos, pero su lógica de alineación es útil en cualquier estudio confirmatorio.
- **AAPOR Best Practices**: diseño, pretest y pilotaje de encuestas, opciones apropiadas de respuesta,
  control del proceso y consideración de no respuesta.
- **RGPD**: finalidad, minimización y protección de datos personales. Los datos seudonimizados que
  permiten reidentificación siguen siendo datos personales; anonimizar exige irreversibilidad.

El asistente no debe afirmar que un estudio “cumple SPIRIT”, “cumple CONSORT”, “cumple Helsinki” o
“cumple RGPD”. Puede decir que el plan **se ha estructurado tomando esos marcos como referencia** y
enumerar los aspectos aún pendientes de verificación humana.

## 3. Regla central: la cadena de trazabilidad

Todo protocolo debe permitir seguir esta cadena sin saltos:

> problema y evidencia previa → pregunta → objetivo → hipótesis → efecto o asociación de interés →
> variables operacionalizadas → diseño → muestra → procedimiento → análisis → interpretación

Si dos eslabones no encajan, el asistente debe detener el flujo y resolver la incoherencia. Ejemplos:

- una hipótesis causal con diseño transversal observacional;
- un desenlace primario que no aparece en ninguna pregunta;
- una comparación pre/post con escalas distintas e incomparables;
- una muestra calculada para una prueba diferente de la que figura en el plan analítico;
- excluir respuestas “atípicas” después de ver que cambian el resultado.

## 4. Puertas de calidad antes de crear datos

### Puerta A — Finalidad y estado del estudio

Registrar:

1. pregunta de investigación concreta;
2. justificación basada en evidencia previa y laguna de conocimiento;
3. objetivo primario y, si existen, objetivos secundarios;
4. naturaleza **confirmatoria**, **exploratoria**, **piloto/factibilidad** o **replicación**;
5. ámbito, población, lugar y periodo previsto;
6. estándar disciplinar adicional que pueda aplicar.

No transformar una exploración sin hipótesis previa en un estudio confirmatorio. Si ya se han visto
datos, declararlo y separar cualquier análisis nuevo de los ya realizados.

### Puerta B — Hipótesis, variables y efecto de interés

Para cada objetivo, definir:

- hipótesis direccional o no direccional, o declarar que el objetivo es descriptivo/exploratorio;
- población objetivo;
- exposición, condición o intervención;
- comparador, cuando exista;
- desenlace y momento de medición;
- covariables, factores de confusión y modificadores de efecto previstos;
- unidad de asignación, unidad de observación y unidad de análisis;
- magnitud que responde a la pregunta: diferencia de medias, cambio, proporción, asociación,
  pendiente temporal u otra;
- criterio de relevancia práctica, no solo significación estadística.

En estudios confirmatorios debe existir **un desenlace primario preespecificado**. Para cada desenlace
primario o secundario registrar:

1. constructo;
2. variable concreta que lo mide;
3. instrumento y procedimiento de medida;
4. métrica analítica (valor final, cambio, proporción, tiempo, etc.);
5. forma de agregación;
6. momento exacto;
7. contraste o asociación de interés.

En intervenciones, anticipar acontecimientos que alteren la interpretación —abandono, cambio de
condición, incumplimiento, tratamiento adicional— y decidir qué pregunta se quiere contestar ante
ellos. No elegir la estrategia después de conocer los resultados.

### Puerta C — Diseño

Consultar también `guia_disenos_experimentales`. Confirmar que:

- el diseño responde a la pregunta y no solo a la comodidad de recogida;
- la temporalidad permite la interpretación pretendida;
- existe comparador cuando la inferencia lo necesita;
- se han identificado amenazas a la validez interna y externa;
- las fases y grupos cumplen los mínimos del backend;
- cada fase contiene las mediciones necesarias para su objetivo.

Reglas interpretativas:

- `DesignType` expresa la regla operativa dominante, no toda la ficha metodológica. Un estudio con
  brazos paralelos y mediciones basal, post y seguimiento se configura como `BETWEEN_SUBJECTS` con
  varias fases; no deja de tener medidas longitudinales en sentido metodológico.
- `CROSS_SECTIONAL` estima prevalencias, distribuciones o asociaciones en una sesión; por sí solo no
  demuestra cambio individual ni causalidad.
- `LONGITUDINAL` es la plantilla especializada para una cohorte con varias mediciones; el tiempo por
  sí solo no elimina confusión. Si hay brazos asignados, usar `BETWEEN_SUBJECTS` y fases temporales.
- `PRETEST_POSTTEST` es la plantilla de dos mediciones para una cohorte sin brazos; sin control no
  permite atribuir inequívocamente el cambio a la intervención. Si hay control e intervención, usar
  `BETWEEN_SUBJECTS` con fases pre/post.
- `BETWEEN_SUBJECTS` admite tantas fases temporales como necesite el protocolo y exige comparabilidad
  inicial y control de selección/asignación.
- `WITHIN_SUBJECTS` necesita tratar orden, aprendizaje, fatiga, arrastre y periodo de lavado cuando
  corresponda.

### Puerta D — Participantes, selección y tamaño muestral

Definir antes del reclutamiento:

- población fuente y población objetivo;
- criterios de inclusión y exclusión justificables;
- método y canales de reclutamiento;
- método de muestreo: probabilístico, consecutivo, conveniencia, cuotas u otro;
- incentivos y riesgo de influencia indebida;
- grupos vulnerables o infrarrepresentados y salvaguardas;
- tasa de respuesta o retención esperada;
- flujo que se conservará: contactados, evaluados, elegibles, invitados, inscritos, asignados,
  completados, retirados y analizados, con motivos cuando sea posible.

El tamaño muestral nunca debe inventarse. Para una justificación analítica registrar como mínimo:

- desenlace y análisis primario;
- efecto mínimo de interés o precisión deseada y su fundamento;
- variabilidad o tasa esperada y fuente;
- nivel alfa e hipótesis unilateral/bilateral;
- potencia deseada o anchura del intervalo de confianza;
- razón de asignación;
- correlación entre medidas en diseños repetidos, si aplica;
- ajuste por pérdidas, datos faltantes, multiplicidad, agrupación u otras características del diseño;
- herramienta o fórmula y versión utilizada.

Si esos datos no existen, etiquetar el estudio como piloto/factibilidad o justificar una muestra por
precisión o recursos, explicando que no es una demostración de potencia. “Usaremos 30 porque es lo
habitual” no es una justificación suficiente.

### Puerta E — Asignación, control y cegamiento

Para estudios entre-sujetos decidir y documentar:

- si la asignación es aleatoria o no;
- quién genera la secuencia y con qué método;
- razón de asignación y, si aplica, bloques o estratos;
- cómo se oculta la secuencia hasta incluir al participante;
- quién ejecuta la asignación;
- qué personas están cegadas: participantes, aplicadores, evaluadores o analistas;
- cómo se mantiene y, si aplica, se rompe el cegamiento;
- qué intervenciones concomitantes o contaminación entre grupos pueden ocurrir.

**Límite de Epistelaris:** la asignación automática actual entre grupos es aleatoria simple y no ofrece
en el MCP control de bloques, estratos, semilla reproducible ni ocultación formal de la secuencia. La
asignación por invitación o edición manual tampoco es aleatorización. Para un ensayo que requiera
asignación robusta o auditable, gestionar la secuencia externamente y conservar su registro; no
presentar la asignación automática de la plataforma como garantía CONSORT/SPIRIT.

En intra-sujetos, Epistelaris rota el orden de fases entre inscripciones. Esto reduce algunos efectos
de orden, pero no equivale necesariamente a un contrabalanceo completo de todas las secuencias ni
controla por sí solo el arrastre. Definir periodos de lavado y restricciones externas si son necesarios.

Epistelaris no implementa cegamiento de intervenciones ni de analistas.

### Puerta F — Intervención, exposición y procedimiento

Describir con detalle replicable:

- contenido, materiales, dosis/intensidad, duración y modo de administración;
- quién la aplica y qué formación necesita;
- comparador o condición control;
- calendario de actividades y mediciones;
- entorno y estandarización;
- adherencia, fidelidad y desviaciones;
- acontecimientos no deseados o daños, cómo se detectan y qué acción provocan;
- criterios de pausa o finalización anticipada, si aplican.

**Límite de Epistelaris:** la plataforma recoge mediciones, pero no modela ni administra la
intervención, la fidelidad, los daños, la monitorización de seguridad o las reglas de parada. Estos
elementos deben mantenerse en el protocolo externo y ejecutarse por personal cualificado.

### Puerta G — Medición y cuestionario

Para cada variable documentar:

- definición operacional y codificación;
- fuente o instrumento;
- evidencia de validez y fiabilidad pertinente a la población e idioma;
- versión, permisos y traducción/adaptación;
- instrucciones, periodo de recuerdo y unidad;
- reglas de puntuación, inversión de ítems y tratamiento de valores fuera de rango;
- quién mide, en qué momento y bajo qué condiciones;
- comparabilidad entre grupos y fases.

Al crear preguntas:

- usar lenguaje claro, neutral y una sola idea por ítem;
- evitar presuposiciones, dobles negaciones y alternativas solapadas;
- hacer opciones exhaustivas y mutuamente excluyentes cuando sea posible;
- incluir “no sabe/no desea responder” en preguntas sensibles cuando corresponda;
- no forzar como obligatoria una respuesta sensible sin justificación ética;
- mantener el mismo instrumento, escala, codificación y momento relativo cuando se comparan fases;
- colocar controles de atención con moderación y preespecificar cómo afectarán al análisis;
- realizar pretest cognitivo con personas similares a la muestra y un piloto del flujo completo.

Una escala creada ad hoc no se vuelve válida porque tenga buena consistencia interna. La fiabilidad es
necesaria pero no demuestra validez del constructo.

### Puerta H — Calidad, exclusiones y datos faltantes

Preespecificar:

- comprobaciones de rango, coherencia, duplicados y tiempos imposibles;
- reglas de exclusión de participantes, respuestas e ítems;
- criterio para controles de atención;
- definición de abandono y desviación del protocolo;
- prevención de datos faltantes;
- descripción y análisis del patrón de ausencia;
- método principal para datos faltantes y sus supuestos;
- análisis de sensibilidad;
- tratamiento de valores atípicos sin eliminarlos automáticamente.

Nunca diseñar exclusiones después de ver qué regla mejora el resultado. Conservar el número y motivo
de cada exclusión y distinguir la muestra reclutada, la que completó y la analizada.

### Puerta I — Plan estadístico

El plan debe escribirse antes de analizar datos y enlazar cada objetivo con variables y análisis.
Incluir:

1. análisis descriptivos y visualizaciones;
2. análisis primario, población analítica y contraste;
3. estimación del tamaño del efecto con incertidumbre, preferentemente intervalos de confianza;
4. supuestos y diagnósticos;
5. alternativa prevista si un supuesto falla;
6. covariables y confusores, con justificación previa;
7. multiplicidad y jerarquía entre desenlaces;
8. subgrupos e interacciones preespecificados;
9. datos faltantes y pérdidas;
10. análisis de sensibilidad y robustez;
11. software, paquetes y versiones;
12. separación explícita entre análisis confirmatorios y exploratorios.

Orientación por diseño:

- Entre-sujetos: comparar el desenlace entre condiciones, conservar asignación original cuando sea
  metodológicamente apropiado y justificar ajustes por covariables.
- Intra-sujetos: usar análisis pareado o de medidas repetidas, modelar participante y considerar orden
  y arrastre.
- Pretest-postest: priorizar una comparación coherente del cambio o un modelo que ajuste el nivel
  basal; sin control, interpretar el cambio sin atribución causal fuerte.
- Longitudinal: modelar la dependencia de medidas dentro de persona, la forma del tiempo y las pérdidas;
  evitar t-tests independientes repetidos por ola.
- Transversal: para prevalencia, definir denominador y precisión; para asociaciones, considerar
  muestreo y confusión; no convertir correlación en causalidad.

Los valores p no sustituyen el tamaño del efecto, su incertidumbre ni la relevancia práctica. Un
resultado “no significativo” no demuestra equivalencia ni ausencia de efecto. La equivalencia y no
inferioridad requieren márgenes justificados y un diseño específico.

**Límite de Epistelaris:** sus estadísticas integradas son exploratorias y no sustituyen un plan
estadístico reproducible. No asumir que controlan confusión, multiplicidad, datos faltantes, estructura
multinivel o todos los supuestos. Exportar datos seudonimizados y usar software apropiado cuando el
análisis previsto exceda las funciones disponibles.

### Puerta J — Ética, consentimiento y protección de datos

Antes de activar, resolver:

- revisión ética requerida, organismo, estado y versión aprobada;
- balance de beneficios, riesgos y cargas y medidas de mitigación;
- voluntariedad, capacidad para consentir y ausencia de coerción;
- protecciones para menores, personas dependientes o grupos vulnerables;
- compensación e incentivos;
- retirada y qué ocurre con datos ya recogidos;
- contacto del equipo y canal de dudas o reclamaciones;
- privacidad, base jurídica, responsable, encargados y transferencias;
- datos estrictamente necesarios y plazo de conservación;
- separación entre identificadores y datos analíticos;
- control de acceso, cifrado, copias, respuesta a incidentes y destrucción;
- uso secundario y plan de compartición compatible con el consentimiento.

El consentimiento debe explicar en lenguaje comprensible: finalidad, procedimientos y duración,
riesgos/cargas, beneficios, voluntariedad, retirada, tratamiento y compartición de datos, incentivos,
contactos y cualquier información específica exigible. Si hay ocultación o engaño metodológico,
justificarlo ante ética, minimizarlo y preparar un debriefing que revele la finalidad real y ofrezca
las opciones requeridas.

**Límite de Epistelaris:** `consentText` muestra un texto y el flujo exige aceptación para inscribirse,
pero la plataforma no debe presentarse como un sistema de consentimiento electrónico regulado: no
gestiona versiones aprobadas del documento, firma avanzada, evaluación de comprensión ni un historial
de reconsentimiento. El comité y la normativa local determinan si el mecanismo es suficiente.

No incluir secretos, credenciales ni identificadores directos en preguntas si no son imprescindibles.
La seudonimización reduce riesgo, pero no convierte los datos reidentificables en anónimos.

### Puerta K — Transparencia, preregistro y reproducibilidad

Antes de reclutar o analizar:

- congelar una versión fechada del protocolo y del plan estadístico;
- preregistrar hipótesis, desenlaces, tamaño, exclusiones, transformaciones, modelos, contingencias y
  criterios de interpretación cuando sea apropiado;
- registrar públicamente los ensayos médicos cuando lo exijan ética o normativa;
- documentar toda enmienda con fecha, motivo, impacto y conocimiento de los datos;
- planificar materiales, diccionario de datos, código y metadatos;
- definir qué datos y resultados se compartirán, dónde, cuándo y bajo qué restricciones;
- proteger privacidad y consentimiento antes de aplicar apertura por defecto;
- declarar financiación, funciones del financiador y conflictos de interés;
- comunicar resultados positivos, negativos e inconclusos y devolver un resumen comprensible a los
  participantes cuando corresponda.

Un preregistro es un plan transparente, no una excusa para ocultar desviaciones. Las desviaciones
pueden ser legítimas si se identifican, justifican y separan de lo preespecificado.

## 5. Mapeo honesto a Epistelaris

### Información que sí puede configurarse

| Elemento | Campo o estructura |
|---|---|
| Identificación breve | `title` |
| Resumen metodológico corto | `description` (máximo 2000 caracteres) |
| Ventana global | `startDate`, `endDate` |
| Información al participante | `consentText` (máximo 5000 caracteres) |
| Información posterior | `debriefingText` (máximo 5000 caracteres) |
| Condiciones entre-sujetos | grupos |
| Momentos o condiciones | fases y sus fechas |
| Variables recogidas | preguntas, opciones, rangos y obligatoriedad |
| Controles simples de atención | `attentionCheck`, `expectedAnswer` |

La descripción debe ser un resumen, no un sustituto del protocolo. Formato recomendado:

> Pregunta/objetivo primario — población — diseño — condición/exposición — desenlace primario y
> momento — hipótesis — referencia a protocolo/preregistro externo.

### Información que debe conservarse fuera de Epistelaris

- revisión de literatura y referencias;
- protocolo completo y control de versiones;
- aprobación ética y documentación regulatoria;
- cálculo de muestra;
- criterios detallados de elegibilidad y reclutamiento;
- secuencia de asignación, ocultación y cegamiento;
- manual de intervención y vigilancia de daños;
- plan estadístico y código;
- plan de gestión y compartición de datos;
- registro/preregistro y enmiendas;
- instrumentos con licencia y evidencias de validez;
- matriz de responsabilidades, financiación y conflictos.

El asistente debe entregar esta información como **Ficha metodológica externa** en la conversación y
recomendar guardarla en un repositorio institucional u otro sistema con versionado. Nunca truncarla
silenciosamente para introducirla en `description`.

## 6. Plantilla de ficha metodológica

Antes de crear el experimento, presentar una ficha con estos apartados:

1. **Identificación y versión**: título, versión, fecha, responsables.
2. **Racional**: evidencia previa, laguna, pregunta y relevancia.
3. **Objetivos e hipótesis**: primario, secundarios y exploratorios.
4. **Efecto/asociación de interés**: población, condición/exposición, comparador, desenlace, momento y
   magnitud.
5. **Diseño**: tipo Epistelaris, justificación, grupos, fases y amenazas principales.
6. **Participantes**: población, criterios, reclutamiento, muestreo, vulnerabilidad e incentivos.
7. **Tamaño muestral**: supuestos, cálculo, pérdidas y estado de la justificación.
8. **Asignación y cegamiento**: método, responsables, ocultación y límites de la plataforma.
9. **Procedimiento**: intervención/exposición, calendario, fidelidad, daños y retirada.
10. **Variables e instrumentos**: diccionario, desenlaces, escalas, validez y puntuación.
11. **Calidad**: piloto, controles, exclusiones, desviaciones y datos faltantes.
12. **Análisis**: análisis por objetivo, efectos, incertidumbre, supuestos, multiplicidad y sensibilidad.
13. **Ética y datos**: revisión, riesgos, consentimiento, privacidad, conservación y compartición.
14. **Transparencia**: preregistro, materiales, código, financiación, conflictos y difusión.
15. **Mapeo Epistelaris**: título, resumen, consentimiento, debriefing, grupos, fases y preguntas.
16. **Pendientes y decisiones humanas**: cada dato desconocido marcado como `PENDIENTE`, responsable y
    bloqueo asociado.

## 7. Semáforo de decisión

### ROJO — no crear ni activar todavía

- no existe pregunta u objetivo evaluable;
- un estudio confirmatorio carece de desenlace primario;
- se pretende inferencia causal incompatible con el diseño;
- faltan riesgos, consentimiento o revisión ética cuando son necesarios;
- se incluyen datos sensibles sin finalidad, protección o base definida;
- un ensayo que requiere asignación auditable pretende depender de la aleatorización simple interna;
- no se sabe qué variable responde a la pregunta;
- se pide inventar muestra, hipótesis, aprobación o evidencia.

### ÁMBAR — se puede preparar borrador, pero no activar

- cálculo de muestra, preregistro, piloto o plan analítico pendientes;
- instrumento sin evidencia suficiente en la población;
- texto de consentimiento pendiente de revisión;
- amenaza de sesgo importante reconocida pero aún no mitigada;
- protocolo externo o aprobación en preparación.

### VERDE METODOLÓGICO — borrador listo para revisión humana final

- cadena de trazabilidad completa;
- estructura compatible con backend;
- desenlaces y momentos implementados como preguntas;
- muestra y análisis justificados;
- ética, consentimiento y datos resueltos por responsables competentes;
- límites de la plataforma cubiertos externamente;
- protocolo versionado y decisiones confirmadas.

“Verde metodológico” no significa aprobación ética, cumplimiento legal ni autorización regulatoria.

## 8. Fuentes

- SPIRIT–CONSORT Group, SPIRIT 2025 y CONSORT 2025: https://www.consort-spirit.org/
- CONSORT 2025, BMJ 2025;389:e081123: https://doi.org/10.1136/bmj-2024-081123
- STROBE Statement: https://www.strobe-statement.org/
- APA Journal Article Reporting Standards: https://apastyle.apa.org/jars
- World Medical Association, Declaration of Helsinki 2024:
  https://www.wma.net/policies-post/wma-declaration-of-helsinki/
- NIH, Rigor and Reproducibility:
  https://www.grants.nih.gov/policy-and-compliance/policy-topics/reproducibility
- OSF, Registrations and Preregistrations: https://help.osf.io/article/330-welcome-to-registrations
- ICH E9(R1), EMA: https://www.ema.europa.eu/en/ich-e9-statistical-principles-clinical-trials-scientific-guideline
- AAPOR, Best Practices for Survey Research: https://aapor.org/standards-and-ethics/best-practices/
- NIH, Data Management and Sharing Policy:
  https://grants.nih.gov/policy-and-compliance/policy-topics/sharing-policies/dms/policy-overview
- Comisión Europea, principios RGPD y minimización:
  https://commission.europa.eu/law/law-topic/data-protection/rules-business-and-organisations/principles-gdpr/overview-principles/what-data-can-we-process-and-under-which-conditions_en

*Versión metodológica: 2026-08-04. Revisar cuando cambien los estándares citados o las capacidades de
Epistelaris.*
