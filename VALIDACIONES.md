# Reglas de validación — Plataforma Investigación Pro

Documento orientativo de todas las reglas de validación del proyecto tras el refactor que centraliza
la lógica de negocio en `backend/src/main/java/com/research/experimentplatform/validation/` y en
`frontend/src/utils/validation.js`. Sustituye a `REGLAS_FECHAS.md`, que queda obsoleto.

## Arquitectura

**Backend** (`com.research.experimentplatform.validation`):
- `ValidationMessages` — todos los mensajes de error en español, centralizados.
- `DateRangeValidator` — fecha fin al menos 1 hora posterior a fecha inicio (no es obligatorio que
  sean días distintos; sí debe haber un margen mínimo razonable), y fecha fin no en el pasado. Usado
  por Experiment y Phase.
- `StatusTransitionValidator` — primitiva genérica de máquina de estados (`isAllowed(current, target, mapa)`).
- `ExperimentValidator`, `PhaseValidator`, `QuestionValidator`, `ResponseValidator`,
  `EnrollmentValidator`, `InvitationValidator` — un validador `@Component` por dominio, inyectado en
  su Service correspondiente. Cada uno es testeable de forma aislada (ver
  `backend/src/test/java/com/research/experimentplatform/validation/`).

Los DTOs (`*Request.java`) siguen usando anotaciones Jakarta Validation (`@NotBlank`, `@Size`, etc.),
referenciando constantes de `ValidationMessages` para que el mismo concepto (p. ej. "nombre obligatorio")
no tenga dos redacciones distintas en DTOs diferentes.

**Frontend** (`frontend/src/utils/validation.js`):
Funciones puras (`isRequired`, `isDateRangeValid`, `hasMinOptions`, `isMinLength`, `isChecked`,
`isSelected`, `firstError`) reutilizadas por `ExperimentWizard.jsx`, `PhaseModal.jsx`, `GroupModal.jsx`,
`QuestionModal.jsx` y `ParticipantInvite.jsx`. Sin librerías nuevas.

**Avisos de error (que el usuario vea el motivo real de un rechazo)**:
- `ConfirmModal.jsx` (usado para borrar fase/grupo/pregunta/experimento) ahora captura los errores de
  `onConfirm` y los muestra dentro del propio modal. Antes, si el backend rechazaba la operación (p. ej.
  borrar una fase de un experimento `ACTIVE`), el modal no mostraba nada — fallo silencioso, sin aviso.
- `ExperimentDetail/index.jsx` → `handleStatusChange` (activar/finalizar) ahora muestra el mensaje real
  del backend en el modal de error de lanzamiento, en vez del genérico `"No se pudo cambiar el estado"`.
  Esto es importante porque ahí es donde saltan la mayoría de las reglas de activación (fase sin
  preguntas, orden cronológico, recuento de fases/grupos por `DesignType`, etc.) que el chequeo
  preventivo del cliente (`validarLanzamiento`) no cubre al 100%.

## Reglas comunes a todos los experimentos

- Fecha de fin del experimento **al menos 1 hora posterior** a la fecha de inicio (si ambas están
  definidas). No es obligatorio que sean días distintos — un pretest a las 9:00 y un postest a las
  15:00 del mismo día es válido — pero sí debe haber un margen mínimo de 1 hora.
- Fecha de fin no puede estar en el pasado al crear/activar.
- **Fecha de inicio no puede estar en el pasado** al crearla o al editarla (`DateRangeValidator.validateStartNotInPast`).
  Solo se comprueba cuando se fija un `startDate` nuevo — como ya es inmutable una vez `ACTIVE`, en la
  práctica esto solo aplica al crear el experimento o editarlo mientras está en `DRAFT`.
- Transiciones de estado válidas: `DRAFT → ACTIVE`, `ACTIVE → FINISHED`. `FINISHED` es inmutable.
- No se pueden cambiar las fechas de un experimento `FINISHED`; no se puede cambiar la fecha de
  inicio de un experimento `ACTIVE`.
- **Al reducir el rango de fechas del experimento (típicamente el `endDate`, que sigue editable en
  `ACTIVE`), se revalida que ninguna fase existente quede fuera del nuevo rango**
  (`ExperimentValidator.validatePhasesWithinRange`). Antes esto no se comprobaba: las fases quedan
  congeladas una vez `ACTIVE` (no editables), pero el rango del experimento no lo estaba, así que se
  podía reducir el `endDate` por debajo de fases ya existentes sin ningún aviso.
- **Cada fase debe tener al menos 1 pregunta** antes de poder activar el experimento (antes no se
  validaba: se podía activar con fases vacías que no producían ningún dato).
- **El orden cronológico de las fases debe ser coherente con su `phaseOrder`**: si las fases tienen
  `startDate`, la fase con orden N+1 no puede tener una fecha anterior a la fase con orden N (antes no
  se validaba esta consistencia).
- Cada fase: fecha de fin al menos 1 hora posterior a fecha de inicio (mismo criterio que el
  experimento); fechas dentro del rango del experimento (si este tiene fechas definidas); orden de
  fase único dentro del experimento; sin solapamiento temporal
  con otras fases **del mismo grupo** (o sin grupo asignado). Una fase sin `endDate` se considera
  abierta indefinidamente desde su `startDate` a efectos de detectar solapamientos (antes se ignoraba
  por completo, dejando sin detectar solapes entre fases/olas abiertas).
- El orden cronológico (`startDate` vs `phaseOrder`) solo se valida al activar en diseños de **secuencia
  única** (`LONGITUDINAL`, `PRETEST_POSTTEST`). En `WITHIN_SUBJECTS` el orden real lo da el
  contrabalanceo por participante, no el calendario; en `BETWEEN_SUBJECTS` las fases de distintos
  grupos son pistas paralelas independientes — en ambos casos no tiene sentido exigir una única línea
  temporal y la validación se omite.
- **Las fases de grupos distintos en `BETWEEN_SUBJECTS` no se comparan entre sí** para solapamiento ni
  orden cronológico: es el patrón normal de este diseño que las condiciones de los distintos grupos se
  ejecuten en paralelo, durante las mismas fechas. (Antes esto bloqueaba por error la configuración
  estándar de un diseño entre-grupos con el mensaje "fases solapadas".)
- **La estructura del experimento (fases, grupos, `designType`) solo puede modificarse mientras el
  experimento está en `DRAFT`** (`ExperimentValidator.validateStructureEditable`). Antes no existía
  ninguna restricción: se podían crear/editar/borrar fases y grupos, o cambiar el tipo de diseño, en
  un experimento ya `ACTIVE` (o incluso `FINISHED`), lo que podía romper secuencias ya calculadas para
  participantes inscritos (p. ej. el contrabalanceo de `WITHIN_SUBJECTS`) o invalidar las reglas
  estructurales ya verificadas en la activación. Se aplica en `PhaseService` (crear/editar/borrar fase),
  `GroupService` (crear/editar/borrar grupo) y `ExperimentService.updateExperiment` (cambio de
  `designType`).

## Reglas por tipo de diseño (al activar)

| Diseño | Regla estructural | Notas |
|---|---|---|
| **CROSS_SECTIONAL** (transversal) | Exactamente 1 fase | Medición única en un momento puntual |
| **PRETEST_POSTTEST** | Exactamente 2 fases (pretest + postest) | La intervención ocurre fuera de la plataforma |
| **LONGITUDINAL** | Al menos 2 fases, **todas con `startDate`** | Cada fase es un punto temporal (T1, T2...) |
| **WITHIN_SUBJECTS** | Al menos 2 fases (condiciones) | El sistema asigna automáticamente una secuencia contrabalanceada por participante (`EnrollmentService`) |
| **BETWEEN_SUBJECTS** | Al menos 2 grupos; cada grupo con al menos 1 fase asignada | Asignación de participante a grupo aleatoria al inscribirse |

**Descartado deliberadamente** (no automatizable de forma fiable): exigir que pretest/postest, o las
distintas condiciones de WITHIN_SUBJECTS/BETWEEN_SUBJECTS, midan exactamente las mismas preguntas.
Queda como recomendación para el investigador, no como validación de código.

## Reglas durante la recogida de datos (`ResponseValidator`, invocadas desde `ResponseService`)

- El enrollment debe estar `ACTIVE`.
- La pregunta debe pertenecer al experimento del enrollment.
- Diseños "time-gated" (`LONGITUDINAL`, `BETWEEN_SUBJECTS`, `CROSS_SECTIONAL`): no se puede responder
  fuera de la ventana de fechas de la fase. `PRETEST_POSTTEST` y `WITHIN_SUBJECTS` se secuencian por
  finalización, no por calendario.
- `BETWEEN_SUBJECTS`: el participante solo accede a fases de su grupo asignado (o a fases comunes sin grupo).
- `PRETEST_POSTTEST` y `WITHIN_SUBJECTS`: bloqueo secuencial — no se puede acceder a una fase sin haber
  completado todas las preguntas de la fase/condición anterior.
- Las respuestas son inmutables: no se puede responder dos veces la misma pregunta.
- Por tipo de pregunta: `TEXT`/`MULTIPLE_CHOICE`/`NUMBER`/`SCALE`/`BOOLEAN` exigen valor si la pregunta
  es `required`; `MULTIPLE_CHOICE` valida que la opción esté en la lista permitida; `NUMBER`/`SCALE`
  valida rango `minValue`/`maxValue`.

## Invitaciones (`InvitationValidator`)

Una invitación no es usable si: ya fue `ACCEPTED`, fue `DECLINED`, ya está marcada `EXPIRED`, o su
`expiresAt` ya pasó (en cuyo caso se marca `EXPIRED` en el momento de la comprobación).

## Frontend — formularios

| Formulario | Reglas |
|---|---|
| `ExperimentWizard` (paso 1) | Título obligatorio; fecha fin posterior a fecha inicio |
| `PhaseModal` / paso 2 del wizard | Nombre obligatorio; fecha fin posterior a fecha inicio |
| `GroupModal` / paso 3 del wizard | Nombre obligatorio |
| `QuestionModal` / paso 4 del wizard | Texto obligatorio; fase seleccionada; `MULTIPLE_CHOICE` con al menos 2 opciones |
| `ParticipantInvite` | Checkbox de consentimiento marcado; contraseña de al menos 6 caracteres |

Estas reglas son una primera verificación en el cliente; el backend es la autoridad final y revalida
todo en `ResponseValidator`/`ExperimentValidator`/etc.

## Fuera de alcance de este refactor

- Secretos expuestos en `.env.railway` (problema de seguridad aparte, no de validación).
- Cobertura de tests general, logging estructurado, configuración CORS — detectados durante la
  exploración previa como puntos débiles formales del proyecto, pero no abordados aquí.
