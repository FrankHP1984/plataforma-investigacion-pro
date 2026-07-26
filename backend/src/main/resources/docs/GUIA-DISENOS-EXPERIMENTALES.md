# Guía de diseños experimentales

**Propósito de este documento.** Es el recurso metodológico que el servidor MCP expone a la IA. Cuando un investigador pide crear un experimento, la IA consulta esta guía para (1) identificar el diseño adecuado a su pregunta de investigación, (2) reunir los datos que ese diseño necesita, y (3) evitar configuraciones inválidas **antes** de llamar a la herramienta de creación.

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

---

## Árbol de decisión rápido

Usa estas preguntas para orientar al investigador hacia el diseño correcto:

1. **¿Los mismos participantes pasan por todas las condiciones, o cada participante ve solo una?**
   - Los mismos → intra-sujetos, longitudinal o pretest-postest.
   - Distintos participantes por condición → entre-sujetos o transversal.

2. **¿Hay una intervención con una medición antes y otra después?**
   - Sí → **Pretest-Postest**.

3. **¿Se estudia el cambio a lo largo del tiempo?**
   - Mismos participantes medidos repetidamente durante un periodo largo → **Longitudinal**.
   - Distintos grupos (p. ej., distintas edades) medidos en un solo momento → **Transversal**.

4. **¿Se comparan condiciones en un mismo momento, sin eje temporal?**
   - Cada participante en una sola condición → **Entre-sujetos**.
   - Cada participante en todas las condiciones → **Intra-sujetos**.

---

## 1. Entre-sujetos (Between-Subjects)

**Concepto.** Cada participante experimenta **una sola condición**. Se forman grupos distintos, uno por condición, y se comparan **entre** grupos. Imagina dos filas de personas: la fila A prueba una cosa, la fila B otra, y comparas las dos filas.

**Cuándo usarlo.** Cuando exponer a la misma persona a varias condiciones la contaminaría — porque recordaría la primera, aprendería, o se cansaría. También cuando las condiciones son excluyentes (no puedes ser a la vez del grupo "placebo" y del grupo "fármaco").

**Requisitos de configuración.** Al menos **2 grupos**, cada uno representando una condición. Sin dos grupos no hay nada que comparar.

**Ventajas.** Sin efectos de arrastre ni de práctica: cada persona llega "limpia" a su única condición.

**Riesgos y errores comunes.**
- Un solo grupo: no hay comparación posible. El validador lo rechaza.
- Diferencias entre grupos que en realidad venían de antes (no del tratamiento). Se mitiga con **asignación aleatoria** de participantes a grupos.
- Necesita más participantes que un diseño intra-sujetos para la misma potencia estadística.

**Ejemplo.** Grupo A estudia con música, grupo B en silencio; se compara el rendimiento en un examen entre ambos grupos.

---

## 2. Intra-sujetos (Within-Subjects)

**Concepto.** Los **mismos participantes** pasan por **todas las condiciones**. Cada persona se compara consigo misma. Una sola fila de personas que prueba, una tras otra, todas las condiciones.

**Cuándo usarlo.** Cuando quieres máxima potencia estadística con pocos participantes, y cuando pasar por varias condiciones no arruina la medición. Cada persona es su propio control, lo que elimina las diferencias individuales de la comparación.

**Requisitos de configuración.** Un grupo de participantes que recorre **varias fases o condiciones** sucesivas.

**Ventajas.** Muchísima potencia con pocos sujetos; controla la variabilidad entre personas.

**Riesgos y errores comunes.**
- **Efectos de orden**: lo que se prueba primero influye en lo siguiente (práctica, fatiga, aprendizaje). Se mitiga con **contrabalanceo** — variar el orden de las condiciones entre participantes.
- Si el investigador no ha pensado en el orden, adviértele: es la trampa clásica de este diseño.

**Ejemplo.** Cada participante resuelve tareas con tres tipos de interfaz distintos, y se compara su tiempo en las tres.

---

## 3. Pretest-Postest

**Concepto.** Los **mismos participantes** se miden **antes y después** de una intervención, para detectar el cambio que esta produce. Una foto antes, una foto después, y comparas las dos.

**Cuándo usarlo.** Cuando quieres medir el efecto de una intervención concreta sobre un mismo grupo.

**Requisitos de configuración.** **Exactamente 2 fases.** La primera es el Pretest (medición basal), la segunda el Postest (medición final). El orden importa: la plataforma etiqueta automáticamente. **La intervención ocurre fuera de la plataforma**, entre las dos fases; la plataforma no la modela.

**Ventajas.** Sencillo y directo para medir cambio pre/post.

**Riesgos y errores comunes.**
- Número de fases distinto de 2: el validador lo rechaza.
- **Sin grupo de control**, el cambio observado podría deberse a otros factores (el paso del tiempo, la maduración, eventos externos), no a la intervención. Adviértelo: es la principal limitación de validez de este diseño.

**Ejemplo.** Se mide la ansiedad de un grupo antes de un programa de mindfulness (Pretest), se aplica el programa fuera de la plataforma, y se vuelve a medir después (Postest).

---

## 4. Longitudinal

**Concepto.** Los **mismos participantes** se miden **repetidamente a lo largo de un periodo extenso** (meses o años) para estudiar cómo cambian con el tiempo. Sigues a las mismas personas y las fotografías cada cierto tiempo.

**Cuándo usarlo.** Cuando la pregunta es sobre la **evolución** dentro de los mismos individuos: desarrollo, progresión, trayectorias.

**Requisitos de configuración.** **Múltiples fases espaciadas en el tiempo**, con los mismos participantes en todas.

**Ventajas.** Capta el cambio real dentro de cada persona; distingue evolución individual de diferencias entre personas.

**Riesgos y errores comunes.**
- **Attrition (abandono)**: participantes que se pierden por el camino a lo largo de un estudio largo. Es el mayor problema práctico.
- Confundirlo con Pretest-Postest: si solo hay dos mediciones y una intervención en medio, es Pretest-Postest, no longitudinal. El longitudinal estudia el paso del tiempo, no el efecto de una intervención puntual.
- Coste y duración altos.

**Ejemplo.** Se mide el vocabulario de un grupo de niños una vez al año durante cinco años para estudiar su desarrollo lingüístico.

---

## 5. Transversal (Cross-Sectional)

**Concepto.** **Distintos grupos** (por ejemplo, de distintas edades) se miden en **un único momento**. Una sola foto que capta a la vez a personas en distintas etapas. Es la alternativa rápida al longitudinal.

**Cuándo usarlo.** Cuando quieres comparar poblaciones o etapas sin esperar años. Un retrato del "ahora mismo" de varios grupos.

**Requisitos de configuración.** **Varios grupos** medidos en un solo momento temporal.

**Ventajas.** Rápido y barato comparado con el longitudinal; sin abandono, porque no hay seguimiento en el tiempo.

**Riesgos y errores comunes.**
- **Efecto de cohorte**: las diferencias entre grupos de distinta edad pueden deberse a haber crecido en épocas distintas, no a la edad en sí. No se puede separar edad de generación con este diseño.
- Interpretarlo como si fuera longitudinal: un transversal **no** demuestra cambio dentro de las personas, solo diferencias entre grupos en un momento dado. Adviértelo si el investigador saca conclusiones sobre "evolución".

**Ejemplo.** En un mismo mes se mide el uso de redes sociales en tres grupos de edad (15, 30 y 60 años) para comparar patrones.

---

## Tabla resumen

| Diseño | ¿Mismos participantes? | Eje temporal | Configuración mínima | Trampa principal |
|---|---|---|---|---|
| Entre-sujetos | No, uno por condición | No | ≥ 2 grupos | Diferencias previas entre grupos |
| Intra-sujetos | Sí, en todas | No | 1 grupo, varias fases | Efectos de orden |
| Pretest-Postest | Sí | Antes/después | Exactamente 2 fases | Sin control, causa ambigua |
| Longitudinal | Sí | Largo plazo | Varias fases espaciadas | Abandono |
| Transversal | No, grupos distintos | Un momento | Varios grupos | Efecto de cohorte |

---

*Este documento es contenido metodológico; los umbrales exactos (número de grupos, de fases) los impone el backend. Ante cualquier duda, la validación de la plataforma manda.*
