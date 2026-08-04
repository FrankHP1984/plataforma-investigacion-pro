# Guía de diseños experimentales

**Propósito de este documento.** Es el recurso metodológico que el servidor MCP expone a la IA. Cuando un investigador pide crear un experimento, la IA consulta esta guía para (1) identificar el diseño adecuado a su pregunta de investigación, (2) reunir los datos que ese diseño necesita, y (3) evitar configuraciones inválidas **antes** de llamar a la herramienta de creación.

Esta guía resuelve la elección y configuración del diseño. Debe usarse junto con el recurso
`guia_protocolo_investigacion`, que cubre el protocolo completo: hipótesis, desenlaces, muestra,
asignación, medición, análisis, ética, datos y transparencia.

> **Nota para el mantenedor (importante):** este documento debe mantenerse sincronizado con los validadores reales de la plataforma (`DesignTypeRules` y sus estrategias). Si un validador cambia una regla, esta guía debe reflejarlo. La plataforma es la fuente de verdad; este documento es su explicación. Una discrepancia haría que la IA prometiera algo que el backend rechaza.

---

## Instrucciones para la IA

Antes de crear ningún experimento:

1. **Identifica primero el tipo de diseño.** No aceptes "quiero un experimento" sin más. Pregunta por la pregunta de investigación y deduce el diseño con el árbol de decisión de abajo.
2. **Confirma el diseño con el investigador** antes de seguir. Explica en una frase por qué encaja.
3. **Reúne los requisitos de configuración** de ese diseño (fases, grupos, preguntas) según su ficha.
4. **Comprueba los requisitos mínimos** antes de llamar a la herramienta. Si algo no cumple, explícalo y ayuda a corregirlo; no crees un experimento inválido.
5. Si la plataforma devuelve un **error de validación**, tradúcelo a lenguaje claro y propón la corrección. No te limites a repetir el error.

Regla de oro: **tu papel no es rellenar un formulario, es ayudar a diseñar un experimento válido.** Un investigador puede pedir algo metodológicamente incoherente; tu trabajo es reconducirlo con tacto.

### Cómo interpretar `DesignType`

`DesignType` selecciona la **regla operativa dominante** de Epistelaris; no pretende resumir por
sí solo todas las dimensiones metodológicas del protocolo. Las fases completan esa regla y expresan
el calendario y el contenido de la recogida.

- Si cada participante se asigna a un brazo o condición excluyente, usa `BETWEEN_SUBJECTS`, aunque
  además haya basal, postest y múltiples seguimientos.
- Si cada participante recorre todas las condiciones, usa `WITHIN_SUBJECTS`.
- Si se manipulan entre dos y cuatro factores entre sujetos, usa `FACTORIAL`; cada participante se
  asigna a una combinación de niveles. Un 2×2 es el caso más sencillo, no el único.
- Si cada participante se asigna a un brazo y, además, recorre todas las condiciones repetidas,
  usa `MIXED_SUBJECTS`: los grupos son el factor entre sujetos, las condiciones son el factor
  intra-sujeto y las fases son los momentos de medición.
- `PRETEST_POSTTEST` y `LONGITUDINAL` son plantillas especializadas para medidas repetidas cuando
  no se necesita asignación a brazos de la plataforma.

No presentes los siete valores como descripciones científicas totalmente excluyentes. Un protocolo
puede ser, en lenguaje metodológico, «entre sujetos y longitudinal»; en Epistelaris se representa
como `BETWEEN_SUBJECTS` con varias fases temporales.

---

## Árbol de decisión rápido

Usa estas preguntas para orientar al investigador hacia el diseño correcto:

1. **¿Se asigna cada participante a uno de varios brazos o condiciones excluyentes?**
   - Sí, y los brazos son el producto de dos o más factores manipulados → **Factorial**.
   - Sí, y además cada participante recorre todas las condiciones repetidas → **Mixto**.
   - Sí, pero no recorre condiciones repetidas → **Entre-sujetos**, aunque se mida antes, después y en seguimientos. Representa esos
     momentos mediante fases comunes o específicas de grupo.

2. **¿Los mismos participantes pasan por todas las condiciones experimentales?**
   - Sí → **Intra-sujetos**.

3. **Si no hay brazos asignados por la plataforma, ¿hay una intervención concreta con una medición
   antes y otra después?**
   - Sí, con exactamente dos mediciones → **Pretest-Postest**.

4. **Si no hay brazos asignados, ¿se estudia cambio dentro de las mismas personas?**
   - Sí, con mediciones repetidas en varios momentos → **Longitudinal**.
   - No, los datos se recogen una sola vez para describir variables, prevalencias o relaciones → **Transversal**.

Una única sesión de recogida no basta por sí sola para decidir: una comparación de tratamientos
con participantes distintos sigue siendo entre-sujetos; un transversal no asigna condiciones
experimentales y observa a todos con el mismo cuestionario.

---

## 1. Entre-sujetos (Between-Subjects)

**Concepto.** Cada participante queda asignado a **un solo brazo o condición**. Se forman grupos distintos y se comparan **entre** grupos. La misma persona puede ser medida tantas veces como requiera el protocolo dentro de su brazo: basal, postratamiento y seguimientos siguen siendo un diseño entre-sujetos en Epistelaris.

**Cuándo usarlo.** Cuando exponer a la misma persona a varias condiciones la contaminaría — porque recordaría la primera, aprendería, o se cansaría. También cuando las condiciones son excluyentes (no puedes ser a la vez del grupo "placebo" y del grupo "fármaco").

**Requisitos de configuración.** Al menos **2 grupos**, cada uno representando una condición. Cada grupo debe tener al menos **una fase asignada específicamente a él**, y cada fase debe contener al menos una pregunta. Las fases comunes pueden añadirse, pero no sustituyen la fase propia que exige cada grupo. No existe un máximo de fases: pueden utilizarse para pretest, postest y seguimiento longitudinal. Las fechas son opcionales, pero cuando se informan controlan la ventana de respuesta.

**Aleatorización.** En un borrador puede configurarse un plan `SIMPLE` o `PERMUTED_BLOCKS` con muestra
prevista y pesos por grupo (por ejemplo, 1:1 o 2:1). Los bloques permutados exigen al menos dos tamaños
distintos, todos divisibles por la suma de la razón reducida: para 1:1 pueden ser 4, 6 y 8; para 2:1,
6, 9 y 12. La muestra debe poder componerse con bloques completos. La selección de tamaños, sus
fronteras y el orden interno permanecen secretos. `simular_aleatorizacion` genera una secuencia
independiente y devuelve solo balance agregado. Al `bloquear_aleatorizacion`, con confirmación
explícita, el servidor genera una lista central versionada, la oculta y consume una posición
transaccionalmente por inscripción. Nunca expone la siguiente asignación. La versión actual no
implementa estratos; si el estudio los exige, deben marcarse como pendientes metodológicos. Los
experimentos antiguos sin plan conservan el mecanismo heredado y se identifican como tales.

**Ventajas.** Sin efectos de arrastre ni de práctica: cada persona llega "limpia" a su única condición.

**Riesgos y errores comunes.**
- Un solo grupo: no hay comparación posible. El validador lo rechaza.
- Diferencias entre grupos que en realidad venían de antes (no del tratamiento). Se mitiga con **asignación aleatoria** de participantes a grupos.
- Necesita más participantes que un diseño intra-sujetos para la misma potencia estadística.
- Las fechas controlan cuándo se puede responder. Cuando el protocolo exige una secuencia, declara
  `prerequisitePhaseIds`: la plataforma impedirá responder la fase hasta completar sus requisitos.
- Para fases equivalentes de brazos distintos, usa el mismo `measurementKey` (por ejemplo,
  `BASELINE`, `POST` o `MONTH_6`), el mismo `phaseOrder`, tipo y orden de preguntas, y texto idéntico.
  Asigna además `measurementRole` (`BASELINE`, `POST_INTERVENTION`, `FOLLOW_UP`, `INTERMEDIATE` u
  `OTHER`). Las estadísticas compararán los brazos dentro de esa clave de medición.
- `phaseOrder` puede repetirse solamente entre brazos distintos: expresa pistas paralelas del mismo
  momento. Dentro de un brazo, y para fases comunes, el orden sigue siendo único.

**Ejemplo.** Control e intervención completan una medición basal, otra postratamiento y un seguimiento a seis meses. Las fases pueden ser comunes cuando el instrumento sea compartido o específicas cuando el flujo difiera por brazo.

---

## 2. Intra-sujetos (Within-Subjects)

**Concepto.** Los **mismos participantes** pasan por **todas las condiciones**. Cada persona se compara consigo misma. Una sola fila de personas que prueba, una tras otra, todas las condiciones.

**Cuándo usarlo.** Cuando quieres máxima potencia estadística con pocos participantes, y cuando pasar por varias condiciones no arruina la medición. Cada persona es su propio control, lo que elimina las diferencias individuales de la comparación.

**Requisitos de configuración.** Al menos **2 fases o condiciones**. Todos los participantes recorren todas las fases; no se crean grupos experimentales. Cada fase debe contener al menos una pregunta. La plataforma asigna a cada participante una secuencia rotada de las fases para reducir efectos de orden.

**Ventajas.** Muchísima potencia con pocos sujetos; controla la variabilidad entre personas.

**Riesgos y errores comunes.**
- **Efectos de orden**: lo que se prueba primero influye en lo siguiente (práctica, fatiga, aprendizaje). Se mitiga con **contrabalanceo** — variar el orden de las condiciones entre participantes.
- Si el investigador no ha pensado en el orden, adviértele: es la trampa clásica de este diseño.

**Ejemplo.** Cada participante resuelve tareas con tres tipos de interfaz distintos, y se compara su tiempo en las tres.

---

## Diseño mixto (Mixed-Subjects)

**Concepto.** Combina un factor entre sujetos y otro intra-sujeto. Cada participante permanece en
un solo brazo, pero completa todas las condiciones repetidas dentro de ese brazo.

**Configuración.** Crea al menos dos grupos y una o más fases de medición. Después configura el
factor intra-sujeto con dos o más condiciones, una semilla reproducible y `WILLIAMS`,
`LATIN_SQUARE` o `FIXED`. Epistelaris genera eventos fase × condición, reutiliza las preguntas de
la fase y asigna una secuencia contrabalanceada por separado dentro de cada brazo.

**Análisis.** La plataforma entrega descriptivos por celda grupo × condición × momento y, para una
matriz 2 × 2 completa, la diferencia de diferencias. No presenta esa cantidad descriptiva como una
prueba inferencial: la inferencia confirmatoria requiere un modelo mixto validado.

**Riesgos.** Arrastre entre condiciones, desequilibrio de secuencias, celdas vacías, abandono y
confundir fase temporal con condición experimental. Usa orden fijo únicamente si el protocolo lo
justifica y documenta periodos de lavado cuando proceda.

---

## Factorial entre sujetos

**Concepto.** De dos a cuatro factores manipulados producen una celda por cada combinación de
niveles. Cada participante pertenece exclusivamente a una combinación, lo que permite separar los
efectos marginales y estudiar si el efecto de un factor depende del nivel de otro. Un 2×2 produce
cuatro celdas; un 2×3 produce seis y un 2×2×2 produce ocho.

**Configuración.** Selecciona `FACTORIAL` y configura de dos a cuatro factores antes de crear fases.
Cada factor admite de dos a seis niveles y el diseño completo hasta 36 celdas. No crees grupos
manualmente: Epistelaris genera el producto cartesiano y usa sus celdas como grupos. Indica nombres,
códigos estables y una semilla reproducible. Después crea una fase común con el instrumento
compartido, o una fase específica para cada celda si el recorrido realmente difiere.

**Asignación.** La plataforma asigna cada nueva inscripción a una de las celdas menos representadas;
la semilla resuelve los empates de forma reproducible. Las celdas y sus niveles quedan inmutables
para impedir que una edición posterior cambie el significado de respuestas ya recogidas.

**Análisis.** Se calculan medias y desviaciones por celda, medias marginales de cada nivel y, para
cada par de factores, sus medias marginales cruzadas y la máxima diferencia de diferencias. Los
demás factores se marginalizan con igual peso por celda. Estos descriptivos no sustituyen el ANOVA
factorial o modelo lineal preregistrado, sus supuestos, intervalos de confianza, contrastes globales,
correcciones por multiplicidad ni tratamiento de datos faltantes.

**Riesgos.** Una interacción puede hacer engañosa la interpretación aislada de efectos principales.
También deben vigilarse celdas vacías, tamaños insuficientes por celda, multiplicidad y confundir
variables observadas con factores asignados.

---

## 3. Pretest-Postest

**Concepto.** Los **mismos participantes** se miden **antes y después** de una intervención, para detectar el cambio que esta produce. Una foto antes, una foto después, y comparas las dos.

**Cuándo usarlo.** Como plantilla especializada cuando quieres medir antes y después a una misma cohorte sin asignarla a varios brazos de Epistelaris. Si existe control frente a intervención, usa `BETWEEN_SUBJECTS` y representa pretest y postest mediante fases.

**Requisitos de configuración.** **Exactamente 2 fases.** La primera por orden es el Pretest (medición basal) y la segunda el Postest (medición final). Ambas fases requieren **fecha de fin** para impedir solapamientos, y cada una debe contener al menos una pregunta. Si se indican fechas de inicio, su orden debe coincidir con el orden de las fases. **La intervención ocurre fuera de la plataforma**, entre las dos fases; la plataforma no la modela.

**Ventajas.** Sencillo y directo para medir cambio pre/post.

**Riesgos y errores comunes.**
- Número de fases distinto de 2: el validador lo rechaza.
- Omitir la fecha de fin de cualquiera de las dos fases: la plataforma no permitirá crearla o guardarla.
- **Sin grupo de control**, el cambio observado podría deberse a otros factores (el paso del tiempo, la maduración, eventos externos), no a la intervención. Adviértelo: es la principal limitación de validez de este diseño.

**Ejemplo.** Se mide la ansiedad de un grupo antes de un programa de mindfulness (Pretest), se aplica el programa fuera de la plataforma, y se vuelve a medir después (Postest).

---

## 4. Longitudinal

**Concepto.** Los **mismos participantes** se miden **repetidamente a lo largo de un periodo extenso** (meses o años) para estudiar cómo cambian con el tiempo. Sigues a las mismas personas y las fotografías cada cierto tiempo.

**Cuándo usarlo.** Cuando la pregunta es sobre la **evolución** dentro de los mismos individuos: desarrollo, progresión, trayectorias.

**Requisitos de configuración.** Al menos **2 fases** con los mismos participantes. Todas requieren **fecha de inicio** y cada una debe contener al menos una pregunta. Para evitar solapamientos, todas las fases salvo la última deben tener **fecha de fin**; solo la última puede quedar abierta. El orden de las fases debe coincidir con el orden cronológico de sus fechas.

**Ventajas.** Capta el cambio real dentro de cada persona; distingue evolución individual de diferencias entre personas.

**Riesgos y errores comunes.**
- **Attrition (abandono)**: participantes que se pierden por el camino a lo largo de un estudio largo. Es el mayor problema práctico.
- Dejar una fase intermedia sin fecha de fin: se considera abierta indefinidamente y bloquea las fases posteriores por solapamiento.
- Elegirlo para un estudio con brazos de control e intervención: en ese caso usa `BETWEEN_SUBJECTS`
  y representa las distintas olas temporales mediante fases.
- Confundirlo con la plantilla Pretest-Postest de una sola cohorte: si solo hay dos mediciones y una
  intervención en medio, sin brazos asignados, la plantilla más específica es Pretest-Postest.
- Coste y duración altos.

**Ejemplo.** Se mide el vocabulario de un grupo de niños una vez al año durante cinco años para estudiar su desarrollo lingüístico.

---

## 5. Transversal (Cross-Sectional)

**Concepto.** Todos los participantes responden el mismo instrumento en **un único momento**, sin seguimiento temporal ni asignación de condiciones experimentales. Es una fotografía de las variables medidas en una muestra.

**Cuándo usarlo.** Para encuestas, estudios de prevalencia o análisis de relaciones entre variables recogidas una sola vez. Si se quieren comparar edades, perfiles u otras cohortes, esas características se recogen como variables del cuestionario; no se modelan como grupos experimentales de la plataforma.

**Requisitos de configuración.** **Exactamente 1 fase**, con al menos una pregunta. No requiere grupos ni fechas. Todos los participantes ven el mismo cuestionario.

**Ventajas.** Rápido y barato comparado con el longitudinal; sin abandono, porque no hay seguimiento en el tiempo.

**Riesgos y errores comunes.**
- Crear varias fases para representar cohortes o momentos: el validador exige exactamente una. Las cohortes deben representarse mediante variables medidas.
- **Efecto de cohorte**: las diferencias entre perfiles de distinta edad pueden deberse a haber crecido en épocas distintas, no a la edad en sí.
- Interpretarlo como si fuera longitudinal: un transversal **no** demuestra cambio dentro de las personas, solo asociaciones o diferencias observadas en un momento dado.

**Ejemplo.** En una única encuesta se registran la edad y el uso de redes sociales; después se estudia su relación o se comparan perfiles de edad a partir de esas variables.

---

## Tabla resumen

| Diseño | ¿Mismos participantes? | Eje temporal | Configuración mínima | Trampa principal |
|---|---|---|---|---|
| Entre-sujetos | Cada persona permanece en un brazo; puede medirse repetidamente | Libre: basal, post y seguimientos mediante fases | ≥ 2 grupos; cada grupo con fase propia | Diferencias previas y secuencia temporal no forzada |
| Intra-sujetos | Sí, en todas | No | ≥ 2 fases | Efectos de orden |
| Mixto | Cada persona permanece en un brazo y completa todas las condiciones repetidas | Libre: las fases son momentos; las condiciones forman el eje intra-sujeto | ≥ 2 grupos, ≥ 1 fase y ≥ 2 condiciones | Confundir momento con condición o ignorar el arrastre |
| Factorial | Cada persona pertenece a una combinación de niveles | Libre: las fases siguen siendo momentos | 2–4 factores, 2–6 niveles, máximo 36 celdas | Ignorar interacciones o quedarse sin potencia por celda |
| Pretest-Postest | Sí, normalmente una cohorte sin brazos | Antes/después | Exactamente 2 fases, ambas con fecha de fin | Sin control, causa ambigua |
| Longitudinal | Sí, normalmente una cohorte sin brazos | Varios momentos | ≥ 2 fases; todas con inicio | Abandono y solapamientos |
| Transversal | Una medición por participante | Un momento | Exactamente 1 fase, sin grupos experimentales | Confundir asociación con cambio |

---

*Este documento es contenido metodológico; los umbrales exactos (número de grupos, de fases) los impone el backend. Ante cualquier duda, la validación de la plataforma manda.*
