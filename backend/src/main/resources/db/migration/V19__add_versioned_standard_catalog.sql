-- Catálogo metodológico revisable. Los textos son resúmenes editoriales propios de Epistelaris,
-- no reproducciones de las listas protegidas. Fuentes primarias consultadas (CC BY):
-- SPIRIT 2025, BMJ 2025;389:e081477, DOI 10.1136/bmj-2024-081477
-- CONSORT 2025, BMJ 2025;389:e081123, DOI 10.1136/bmj-2024-081123
-- La severidad es una prioridad interna de revisión, no una clasificación de los autores.

create table standard_definitions (
    id                  bigserial primary key,
    code                varchar(80) not null,
    name                varchar(255) not null,
    version             varchar(40) not null,
    publication_date    date not null,
    source_url          varchar(1000) not null,
    scope               varchar(4000) not null,
    status              varchar(20) not null,
    supersedes_id       bigint references standard_definitions(id),
    reviewed_at         timestamp with time zone not null,
    reviewed_by         varchar(128) not null,
    constraint uq_standard_definition_code_version unique (code, version),
    constraint ck_standard_definition_status check (status in ('DRAFT', 'ACTIVE', 'SUPERSEDED')),
    constraint ck_standard_definition_not_self_superseded check (supersedes_id is null or supersedes_id <> id)
);

create table standard_items (
    id                      bigserial primary key,
    standard_definition_id  bigint not null references standard_definitions(id) on delete cascade,
    item_code               varchar(40) not null,
    title                   varchar(255) not null,
    requirement_summary     varchar(2000) not null,
    rationale               varchar(2000) not null,
    section                 varchar(120) not null,
    evidence_expectation    varchar(2000) not null,
    default_severity        varchar(20) not null,
    source_url              varchar(1000) not null,
    display_order           integer not null,
    constraint uq_standard_item_code unique (standard_definition_id, item_code),
    constraint uq_standard_item_order unique (standard_definition_id, display_order),
    constraint ck_standard_item_order check (display_order > 0),
    constraint ck_standard_item_severity check (default_severity in ('CRITICAL', 'MAJOR', 'MINOR'))
);

create index idx_standard_definition_status on standard_definitions(status, code, version);
create index idx_standard_item_order on standard_items(standard_definition_id, display_order);

insert into standard_definitions
    (code, name, version, publication_date, source_url, scope, status, reviewed_at, reviewed_by)
values
    ('SPIRIT_2025', 'Standard Protocol Items: Recommendations for Interventional Trials', '2025',
     date '2025-04-28', 'https://doi.org/10.1136/bmj-2024-081477',
     'Contenido mínimo para describir con transparencia protocolos de ensayos aleatorizados. Se centra en el diseño paralelo habitual; no evalúa por sí solo la calidad del diseño ni sustituye requisitos regulatorios o extensiones aplicables.',
     'ACTIVE', timestamp with time zone '2026-08-04 00:00:00+02', 'EPISTELARIS_METHODOLOGY_REVIEW'),
    ('CONSORT_2025', 'Consolidated Standards of Reporting Trials', '2025',
     date '2025-04-14', 'https://doi.org/10.1136/bmj-2024-081123',
     'Contenido mínimo para informar de forma completa y transparente los resultados de ensayos aleatorizados, con foco en el diseño paralelo habitual. Debe complementarse con las extensiones pertinentes al diseño o intervención.',
     'ACTIVE', timestamp with time zone '2026-08-04 00:00:00+02', 'EPISTELARIS_METHODOLOGY_REVIEW');

insert into standard_items
    (standard_definition_id, item_code, title, requirement_summary, rationale, section,
     evidence_expectation, default_severity, source_url, display_order)
select sd.id, v.item_code, v.title, v.requirement_summary, v.rationale, v.section,
       v.evidence_expectation, v.default_severity, 'https://doi.org/10.1136/bmj-2024-081477', v.display_order
from standard_definitions sd
cross join (values
    ('1', 'Título y resumen', 'Identificar el documento como protocolo y sintetizar población, intervenciones, diseño y métodos.', 'Permite reconocer y recuperar correctamente el protocolo.', 'Información administrativa', 'Título protocolario y resumen estructurado accesibles.', 'MINOR', 1),
    ('2', 'Versión del protocolo', 'Declarar un identificador y una fecha inequívocos para la versión evaluada.', 'Evita confundir planes anteriores, vigentes y enmendados.', 'Información administrativa', 'Versión congelada con número, fecha y trazabilidad.', 'CRITICAL', 2),
    ('3', 'Roles y responsabilidades', 'Identificar autores, patrocinio y órganos responsables, aclarando sus funciones y autoridad.', 'Hace visible quién decide, ejecuta, supervisa y financia.', 'Información administrativa', 'Personas, afiliaciones, contactos y responsabilidades documentadas.', 'MAJOR', 3),
    ('4', 'Registro del ensayo', 'Indicar registro, identificador, enlace y fecha, o el registro previsto si aún no existe.', 'Facilita descubrir el ensayo y contrastar cambios selectivos.', 'Ciencia abierta', 'Referencia verificable del registro y su momento temporal.', 'CRITICAL', 4),
    ('5', 'Acceso al protocolo y al plan analítico', 'Explicar dónde podrán consultarse el protocolo completo y el plan de análisis estadístico.', 'La accesibilidad permite comprobar la preespecificación.', 'Ciencia abierta', 'URI o repositorio versionado para ambos documentos.', 'MAJOR', 5),
    ('6', 'Compartición de datos', 'Definir si se compartirán datos individuales desidentificados, con qué materiales, condiciones y plazos.', 'Promueve reutilización responsable y verificabilidad.', 'Ciencia abierta', 'Plan de disponibilidad, salvaguardas, formato y mecanismo de acceso.', 'MAJOR', 6),
    ('7', 'Financiación y conflictos', 'Declarar apoyos materiales o financieros y conflictos de quienes gobiernan el ensayo.', 'Permite valorar influencias potenciales sobre las decisiones.', 'Ciencia abierta', 'Fuentes, funciones y declaraciones de intereses fechadas.', 'MAJOR', 7),
    ('8', 'Difusión de resultados', 'Prever cómo se comunicarán resultados y cómo se decidirán autorías y apoyos editoriales.', 'Reduce la publicación selectiva y aclara responsabilidades.', 'Ciencia abierta', 'Plan de difusión, públicos, autoría y uso de redactores.', 'MAJOR', 8),
    ('9', 'Antecedentes y justificación', 'Explicar la evidencia previa, la incertidumbre y la elección del comparador.', 'Conecta la pregunta con una necesidad científica legítima.', 'Introducción', 'Síntesis razonada de evidencia y justificación del comparador.', 'MAJOR', 9),
    ('10', 'Objetivos', 'Formular objetivos o hipótesis específicos e incluir la evaluación prevista de beneficios y daños.', 'Los objetivos gobiernan desenlaces, tamaño y análisis.', 'Introducción', 'Objetivos versionados, diferenciando principal y secundarios.', 'CRITICAL', 10),
    ('11', 'Participación de pacientes y público', 'Describir cómo participaron o participarán pacientes y público, o justificar su ausencia.', 'Aporta relevancia y transparencia al desarrollo del ensayo.', 'Introducción', 'Actividades, etapas, participantes e influencia documentadas.', 'MAJOR', 11),
    ('12', 'Diseño del ensayo', 'Precisar tipo de diseño, marco conceptual, proporción de asignación y cambios permitidos.', 'Hace interpretable la estructura causal y operativa.', 'Métodos: diseño', 'Diseño formal, brazos, unidad, razón y marco de superioridad o equivalencia.', 'CRITICAL', 12),
    ('13', 'Entorno y centros', 'Describir escenarios, centros y países donde se realizará el ensayo.', 'El contexto condiciona ejecución y aplicabilidad.', 'Métodos: participantes', 'Listado o caracterización verificable de centros y entornos.', 'MAJOR', 13),
    ('14', 'Elegibilidad', 'Definir por separado criterios para participantes y para centros o profesionales que administran la intervención.', 'Evita selección ambigua y delimita la población objetivo.', 'Métodos: participantes', 'Criterios inclusivos y exclusivos versionados para cada nivel.', 'CRITICAL', 14),
    ('15', 'Intervenciones y comparadores', 'Especificar cada intervención con detalle reproducible, modificaciones, adherencia y cuidados concomitantes.', 'Permite ejecutar, replicar y distinguir los brazos.', 'Métodos: intervenciones', 'Definiciones operativas, materiales, dosis o intensidad y reglas de adaptación.', 'CRITICAL', 15),
    ('16', 'Desenlaces', 'Definir desenlaces principales y secundarios, variables, métricas, métodos de agregación y momentos de medida.', 'Previene flexibilidad analítica y resultados selectivos.', 'Métodos: desenlaces', 'Ficha versionada por desenlace con instrumento, tiempo y estimando previsto.', 'CRITICAL', 16),
    ('17', 'Daños', 'Planificar cómo se identificarán, registrarán, evaluarán y comunicarán resultados adversos.', 'La evaluación de beneficios exige una vigilancia de daños explícita.', 'Métodos: daños', 'Plan de seguridad, definiciones, ventanas, responsables y escalado.', 'CRITICAL', 17),
    ('18', 'Cronograma del participante', 'Representar inscripción, intervenciones, evaluaciones y visitas con ventanas temporales.', 'Coordina la ejecución y revela cuándo se genera cada dato.', 'Métodos: cronograma', 'Calendario tabular o diagrama con puntos y tolerancias temporales.', 'MAJOR', 18),
    ('19', 'Tamaño muestral', 'Justificar el número previsto mediante supuestos, efecto, precisión, potencia y pérdidas.', 'Permite valorar si el ensayo responde a sus objetivos.', 'Métodos: tamaño muestral', 'Cálculo reproducible y parámetros con fuente o justificación.', 'CRITICAL', 19),
    ('20', 'Reclutamiento', 'Describir estrategias para alcanzar la muestra y el periodo esperado de captación.', 'La factibilidad afecta validez, plazos y representatividad.', 'Métodos: reclutamiento', 'Canales, responsables, metas, fechas y contingencias.', 'MAJOR', 20),
    ('21', 'Generación de la secuencia', 'Definir cómo se generará la secuencia aleatoria, incluido método, restricciones y estratos.', 'Una secuencia impredecible sustenta comparabilidad y ausencia de selección.', 'Métodos: asignación', 'Especificación congelada con algoritmo, semilla protegida, bloques y estratos.', 'CRITICAL', 21),
    ('22', 'Ocultación de la asignación', 'Explicar el mecanismo que mantiene oculta la próxima asignación hasta incorporar al participante.', 'Evita que el conocimiento previo altere la inclusión.', 'Métodos: asignación', 'Mecanismo, custodio, permisos y registro de revelaciones.', 'CRITICAL', 22),
    ('23', 'Implementación de la asignación', 'Separar quién genera la secuencia, quién recluta y quién ejecuta la asignación.', 'Hace auditable la independencia de funciones.', 'Métodos: asignación', 'Matriz de roles y eventos de generación, inscripción y asignación.', 'CRITICAL', 23),
    ('24', 'Cegamiento y desenmascaramiento', 'Indicar quién permanecerá cegado, cómo se sostendrá y cuándo podrá romperse el cegamiento.', 'Limita sesgos de conducta y evaluación y gestiona emergencias.', 'Métodos: cegamiento', 'Plan por rol, similitud de intervenciones y procedimiento de revelación.', 'CRITICAL', 24),
    ('25', 'Recogida y retención de datos', 'Definir instrumentos, calidad de las mediciones, formación y medidas para conservar participantes y datos.', 'Protege integridad, comparabilidad y completitud.', 'Métodos: datos', 'Instrumentos versionados, procedimientos y plan de seguimiento de pérdidas.', 'MAJOR', 25),
    ('26', 'Gestión de datos', 'Describir entrada, codificación, seguridad, calidad, almacenamiento, acceso y conservación de los datos.', 'Una cadena de custodia clara reduce errores y usos indebidos.', 'Métodos: datos', 'Plan de gestión, diccionario, controles y reglas de acceso y archivo.', 'CRITICAL', 26),
    ('27', 'Métodos estadísticos', 'Preespecificar análisis principales, secundarios, subgrupos, datos ausentes, población analítica y sensibilidad.', 'Reduce decisiones oportunistas después de observar resultados.', 'Métodos: análisis', 'Plan estadístico versionado con modelos, contrastes y supuestos.', 'CRITICAL', 27),
    ('28', 'Comité y análisis intermedios', 'Definir responsabilidades de supervisión, análisis intermedios y criterios para continuar, modificar o detener.', 'Controla decisiones que pueden afectar seguridad e inferencia.', 'Métodos: monitorización', 'Carta del comité, calendario, límites y reglas de parada.', 'CRITICAL', 28),
    ('29', 'Monitorización del ensayo', 'Planificar la monitorización proporcional al riesgo y explicar su independencia y alcance.', 'Detecta desviaciones que amenazan participantes o datos.', 'Métodos: monitorización', 'Plan, responsables, frecuencia, independencia y gestión de hallazgos.', 'CRITICAL', 29),
    ('30', 'Aprobación ética', 'Prever la solicitud de revisión por comité de ética o autoridad equivalente.', 'La ejecución requiere control ético externo pertinente.', 'Ética y difusión', 'Comité, estado, referencia, fechas y evidencia documental.', 'CRITICAL', 30),
    ('31', 'Enmiendas', 'Definir cómo se registrarán, aprobarán y comunicarán modificaciones importantes del protocolo.', 'Mantiene alineados protocolo, registro, centros y participantes.', 'Ética y difusión', 'Historial de versiones, motivo, aprobación y destinatarios.', 'CRITICAL', 31),
    ('32', 'Consentimiento', 'Explicar quién obtendrá consentimiento o asentimiento, cómo y para qué usos adicionales, si existen.', 'Protege la decisión informada y la autonomía del participante.', 'Ética y difusión', 'Documento versionado, proceso, responsable, aceptación y opciones auxiliares.', 'CRITICAL', 32),
    ('33', 'Confidencialidad', 'Describir protección de información personal antes, durante y después del ensayo.', 'Reduce riesgos de privacidad durante todo el ciclo de vida.', 'Ética y difusión', 'Medidas de minimización, seudonimización, acceso, transferencia y conservación.', 'CRITICAL', 33),
    ('34', 'Atención y compensación posteriores', 'Declarar cuidados auxiliares o posteriores y compensación por daños, o justificar que no proceden.', 'Aclara obligaciones con quienes asumen riesgos por participar.', 'Ética y difusión', 'Cobertura, condiciones, proveedor, contacto y justificación de no aplicabilidad.', 'MAJOR', 34)
) as v(item_code, title, requirement_summary, rationale, section, evidence_expectation, default_severity, display_order)
where sd.code = 'SPIRIT_2025' and sd.version = '2025';

insert into standard_items
    (standard_definition_id, item_code, title, requirement_summary, rationale, section,
     evidence_expectation, default_severity, source_url, display_order)
select sd.id, v.item_code, v.title, v.requirement_summary, v.rationale, v.section,
       v.evidence_expectation, v.default_severity, 'https://doi.org/10.1136/bmj-2024-081123', v.display_order
from standard_definitions sd
cross join (values
    ('1', 'Título y resumen', 'Identificar claramente el informe como ensayo aleatorizado y ofrecer un resumen estructurado de métodos y resultados.', 'Facilita identificación, cribado y comprensión inicial.', 'Título y resumen', 'Título inequívoco y resumen con diseño, participantes, intervenciones, resultados y daños.', 'MAJOR', 1),
    ('2', 'Registro', 'Informar registro, identificador, enlace y fecha de registro del ensayo.', 'Permite contrastar lo publicado con el registro temporal.', 'Ciencia abierta', 'Referencia verificable y fecha respecto al inicio del reclutamiento.', 'CRITICAL', 2),
    ('3', 'Acceso al protocolo y al plan', 'Indicar dónde pueden consultarse protocolo y plan de análisis estadístico.', 'Hace comprobables la preespecificación y las modificaciones.', 'Ciencia abierta', 'Enlaces a versiones fechadas de protocolo y plan analítico.', 'MAJOR', 3),
    ('4', 'Compartición de datos', 'Declarar disponibilidad de datos individuales desidentificados, código y materiales, con condiciones y calendario.', 'Favorece comprobación y reutilización responsable.', 'Ciencia abierta', 'Declaración de disponibilidad precisa y mecanismo de solicitud o acceso.', 'MAJOR', 4),
    ('5', 'Financiación y conflictos', 'Identificar apoyos, papel de financiadores y conflictos relevantes de quienes dirigieron el ensayo.', 'Permite valorar influencias potenciales sobre el informe.', 'Ciencia abierta', 'Fuentes, contribuciones y declaraciones de intereses completas.', 'MAJOR', 5),
    ('6', 'Antecedentes', 'Exponer contexto científico, incertidumbre y justificación del comparador utilizado.', 'Sitúa la pregunta y evita interpretar el ensayo de forma aislada.', 'Introducción', 'Síntesis de evidencia previa y razón de la comparación.', 'MAJOR', 6),
    ('7', 'Objetivos', 'Declarar objetivos o hipótesis específicos, incluidos beneficios y daños relevantes.', 'Define qué pretendía responder el ensayo.', 'Introducción', 'Objetivos principales y secundarios coherentes con protocolo y registro.', 'CRITICAL', 7),
    ('8', 'Participación de pacientes y público', 'Explicar cómo participaron pacientes o público en diseño, ejecución o difusión, o declarar su ausencia.', 'Visibiliza su contribución y la relevancia del estudio.', 'Introducción', 'Actividades, etapas e influencia real documentadas.', 'MAJOR', 8),
    ('9', 'Diseño realizado', 'Describir diseño, marco conceptual y razón de asignación efectivamente utilizados.', 'Permite interpretar comparaciones y estimandos.', 'Métodos: diseño', 'Diseño, brazos, unidad de asignación y marco analítico.', 'CRITICAL', 9),
    ('10', 'Cambios del protocolo', 'Identificar cambios importantes tras comenzar el ensayo y explicar cuándo y por qué ocurrieron.', 'Distingue decisiones preespecificadas de adaptaciones posteriores.', 'Métodos: diseño', 'Enmiendas y desviaciones enlazadas a versiones, fechas y razones.', 'CRITICAL', 10),
    ('11', 'Entorno y centros', 'Describir lugares, contextos y periodos donde se ejecutó el ensayo.', 'El contexto condiciona implementación y generalización.', 'Métodos: participantes', 'Centros, países, niveles asistenciales y fechas pertinentes.', 'MAJOR', 11),
    ('12', 'Elegibilidad', 'Informar criterios aplicados a participantes y, cuando proceda, a centros y profesionales.', 'Define la muestra observada y posibles límites de selección.', 'Métodos: participantes', 'Criterios efectivos y excepciones o cambios registrados.', 'CRITICAL', 12),
    ('13', 'Intervenciones y comparadores', 'Describir con detalle reproducible lo planificado y administrado en cada grupo.', 'Permite replicar el contraste y entender exposición y adherencia.', 'Métodos: intervenciones', 'Componentes, dosis o intensidad, adaptaciones, adherencia y cuidados concomitantes.', 'CRITICAL', 13),
    ('14', 'Desenlaces', 'Definir todos los desenlaces informados, su medida, métrica, agregación, momento y cambios respecto al plan.', 'Evita ambigüedad y hace visibles selecciones posteriores.', 'Métodos: desenlaces', 'Definiciones completas y trazabilidad de cambios con motivo.', 'CRITICAL', 14),
    ('15', 'Evaluación de daños', 'Explicar cómo se recogieron y clasificaron eventos adversos y otros resultados no deseados.', 'La interpretación del beneficio requiere métodos de seguridad transparentes.', 'Métodos: daños', 'Definiciones, vigilancia, ventanas, codificación y responsables.', 'CRITICAL', 15),
    ('16', 'Tamaño y análisis intermedios', 'Explicar cómo se determinó la muestra y cualquier análisis intermedio o regla de parada.', 'Aclara precisión, potencia y decisiones anticipadas.', 'Métodos: tamaño y monitorización', 'Cálculo reproducible, supuestos, ajustes y reglas utilizadas.', 'CRITICAL', 16),
    ('17', 'Generación de secuencia', 'Informar el método aleatorio, restricciones, bloques y estratificación aplicados.', 'Permite valorar impredecibilidad y equilibrio de la asignación.', 'Métodos: aleatorización', 'Especificación ejecutada del algoritmo y sus parámetros.', 'CRITICAL', 17),
    ('18', 'Ocultación de la asignación', 'Describir cómo se impidió conocer la asignación antes de incorporar definitivamente al participante.', 'Ayuda a valorar el riesgo de selección.', 'Métodos: aleatorización', 'Mecanismo, custodio, acceso y momento de revelación.', 'CRITICAL', 18),
    ('19', 'Implementación', 'Indicar quién generó la secuencia, inscribió participantes y asignó intervenciones.', 'Revela separación o solapamiento de funciones sensibles.', 'Métodos: aleatorización', 'Roles y registros de las acciones de asignación.', 'CRITICAL', 19),
    ('20', 'Cegamiento', 'Informar quién fue cegado, cómo se mantuvo, similitud de intervenciones y roturas ocurridas.', 'Permite juzgar sesgos de conducta y medición.', 'Métodos: cegamiento', 'Cegamiento por rol, procedimientos y eventos de desenmascaramiento.', 'CRITICAL', 20),
    ('21', 'Métodos estadísticos', 'Describir análisis por desenlace, población, datos ausentes, subgrupos, ajustes y sensibilidad.', 'Hace reproducible la inferencia y visibles decisiones post hoc.', 'Métodos: análisis', 'Plan aplicado, modelos, estimandos, intervalos y desviaciones del plan.', 'CRITICAL', 21),
    ('22', 'Flujo de participantes', 'Mostrar por grupo cuántas personas fueron evaluadas, asignadas, tratadas, seguidas y analizadas, con exclusiones.', 'Permite reconstruir pérdidas y denominadores.', 'Resultados: participantes', 'Diagrama y recuentos coherentes con motivos por etapa y brazo.', 'CRITICAL', 22),
    ('23', 'Reclutamiento', 'Informar fechas de captación y seguimiento y explicar finalización o detención anticipada.', 'Sitúa temporalmente el ensayo y sus cambios operativos.', 'Resultados: participantes', 'Fechas reales, metas, cierre y motivos de parada.', 'MAJOR', 23),
    ('24', 'Intervención recibida y cuidados', 'Describir cuánto de cada intervención se administró realmente, adherencia y tratamientos concomitantes.', 'Distingue asignación de exposición efectiva y fidelidad.', 'Resultados: intervención', 'Dosis o intensidad, entregas, adherencia, modificaciones y cointervenciones por brazo.', 'CRITICAL', 24),
    ('25', 'Datos basales', 'Presentar características iniciales relevantes por grupo sin convertirlas en pruebas de asignación exitosa.', 'Ayuda a describir la muestra e interpretar precisión y aplicabilidad.', 'Resultados: datos basales', 'Tabla por brazo con denominadores y datos ausentes.', 'MAJOR', 25),
    ('26', 'Números analizados', 'Indicar para cada análisis cuántos participantes se incluyeron por grupo y según qué asignación.', 'Los denominadores y la población analítica determinan la interpretación.', 'Resultados: análisis', 'Recuentos por brazo, población analítica y desviaciones de asignación.', 'CRITICAL', 26),
    ('27', 'Resultados y daños', 'Presentar estimaciones por grupo y contraste con precisión, junto con daños por brazo y gravedad.', 'Permite valorar magnitud, incertidumbre y balance beneficio-riesgo.', 'Resultados: desenlaces', 'Resultados completos, intervalos, denominadores, eventos adversos y gravedad.', 'CRITICAL', 27),
    ('28', 'Análisis adicionales', 'Distinguir análisis adicionales preespecificados de los exploratorios o post hoc.', 'Evita atribuir el mismo peso confirmatorio a análisis no planificados.', 'Resultados: análisis adicionales', 'Listado, método, estimaciones y etiqueta de preespecificación.', 'MAJOR', 28),
    ('29', 'Interpretación', 'Interpretar beneficios y daños considerando multiplicidad, evidencia previa y consistencia con el diseño.', 'Promueve conclusiones proporcionales a los resultados.', 'Discusión', 'Conclusiones vinculadas a estimaciones, incertidumbre y contexto externo.', 'MAJOR', 29),
    ('30', 'Limitaciones', 'Explicar fuentes de sesgo, imprecisión, multiplicidad y límites de aplicabilidad.', 'Hace explícita la incertidumbre que condiciona el uso de los hallazgos.', 'Discusión', 'Limitaciones específicas, dirección probable e impacto en conclusiones.', 'MAJOR', 30)
) as v(item_code, title, requirement_summary, rationale, section, evidence_expectation, default_severity, display_order)
where sd.code = 'CONSORT_2025' and sd.version = '2025';

-- Guardas de revisión: la migración debe fallar si se edita accidentalmente la carga incompleta.
do $$
begin
    if (select count(*) from standard_items si join standard_definitions sd on sd.id = si.standard_definition_id
        where sd.code = 'SPIRIT_2025' and sd.version = '2025') <> 34 then
        raise exception 'SPIRIT 2025 catalog must contain 34 numbered items';
    end if;
    if (select count(*) from standard_items si join standard_definitions sd on sd.id = si.standard_definition_id
        where sd.code = 'CONSORT_2025' and sd.version = '2025') <> 30 then
        raise exception 'CONSORT 2025 catalog must contain 30 numbered items';
    end if;
end $$;
