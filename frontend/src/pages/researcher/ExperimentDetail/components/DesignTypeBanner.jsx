// Consolida los banners explicativos de DesignType que antes vivían repetidos casi
// idénticos dentro de ExperimentDetail/index.jsx — solo cambiaban colores y texto.
const BANNER_CONTENT = {
  PRETEST_POSTTEST: {
    accent: '#00D4AA', titleColor: '#00D4AA', tipColor: '#00D4AA99',
    title: 'Diseño Pretest–Postest',
    intro: <>Plantilla para una <strong>misma cohorte sin brazos asignados</strong>, medida antes y después de una intervención.
      Si necesitas control frente a intervención, elige <strong>Entre grupos</strong> y crea allí las fases pretest y postest.</>,
    items: [
      <><strong>2 fases obligatorias.</strong> La primera se etiqueta automáticamente como <em>Pretest</em> y la segunda como <em>Postest</em>. El orden de creación importa.</>,
      <>Cada fase debe tener sus propias <strong>preguntas</strong>. Pueden ser iguales en ambas fases (para comparar directamente) o distintas según tu hipótesis.</>,
      <>La <strong>intervención</strong> ocurre fuera de la plataforma, entre las dos fases. La plataforma no la gestiona, solo recoge las mediciones antes y después.</>,
    ],
    tip: 'Consejo: activa el experimento cuando todos los participantes estén inscritos y hayas verificado que el Pretest está bien configurado antes de lanzarlo.',
  },
  BETWEEN_SUBJECTS: {
    accent: '#6C4DE6', titleColor: '#A78BF9', tipColor: '#A78BF999',
    title: 'Diseño Entre grupos (Between-Subjects)',
    intro: <>Cada participante permanece en un único brazo o condición experimental. El diseño puede incluir <strong>tantas mediciones temporales como necesites</strong>:
      basal, postratamiento y seguimientos siguen siendo parte del mismo diseño entre grupos.</>,
    items: [
      <><strong>Al menos 2 grupos</strong> (ej. {'"'}Control{'"'} y {'"'}Experimental{'"'}). Créalos primero en la pestaña <strong>Grupos</strong> antes de invitar participantes.</>,
      <><strong>Al menos una fase propia por grupo</strong>, además de las fases comunes que necesites. Puedes crear pretest, postest y múltiples seguimientos con sus fechas.</>,
      <>Los participantes se asignan a un grupo al aceptar la invitación. Una vez asignados, <strong>solo responden las fases de su grupo</strong> más las fases comunes.</>,
      <>Las fechas controlan la ventana de respuesta, pero no fuerzan por sí solas que se complete una fase antes de la siguiente; evita solapamientos si el orden es obligatorio.</>,
    ],
    tip: 'Consejo: usa nombres consistentes para momentos equivalentes entre brazos, por ejemplo "Post — Control" y "Post — Intervención".',
  },
  CROSS_SECTIONAL: {
    accent: '#FB923C', titleColor: '#FB923C', tipColor: '#FB923C99',
    title: 'Diseño Transversal (Cross-Sectional)',
    intro: <>Todos los participantes son medidos en un <strong>único momento</strong>, sin seguimiento temporal ni condiciones distintas por grupo.
      Es el diseño más sencillo: ideal para encuestas, cuestionarios de perfil o estudios de prevalencia.</>,
    items: [
      <><strong>Exactamente una fase</strong> con todas las preguntas del estudio. La plataforma no permite activar un diseño transversal con más de una.</>,
      <>No es necesario configurar grupos ni fechas. Todos los participantes ven exactamente el mismo cuestionario.</>,
      <>En cuanto un participante responde <strong>todas las preguntas</strong>, su inscripción pasa automáticamente a <em>Completada</em>. No puede modificar sus respuestas después.</>,
    ],
    tip: 'Consejo: revisa el orden de las preguntas antes de activar el experimento, ya que los participantes no podrán volver atrás una vez completada la sesión.',
  },
  LONGITUDINAL: {
    accent: '#60A5FA', titleColor: '#60A5FA', tipColor: '#60A5FA99',
    title: 'Diseño Longitudinal',
    intro: <>Plantilla para seguir a una <strong>misma cohorte sin brazos asignados</strong> en múltiples momentos (T1, T2, T3…).
      Si comparas control e intervención con seguimientos, elige <strong>Entre grupos</strong> y representa los momentos mediante fases.</>,
    items: [
      <><strong>Al menos 2 fases</strong>, cada una representando un punto temporal (ej. T1 = semana 0, T2 = semana 4, T3 = semana 8).</>,
      <>Cada fase debe tener <strong>fecha de inicio y fecha de cierre</strong>. Los participantes solo pueden responder esa fase dentro de esa ventana de tiempo.</>,
      <>El badge de estado de cada fase (<em>Próxima / Ventana abierta / Cerrada</em>) se actualiza automáticamente en función de la fecha actual.</>,
      <>Si una fase no tiene fechas configuradas, <strong>no se controla la ventana</strong> y los participantes podrían responderla en cualquier momento.</>,
    ],
    tip: 'Consejo: planifica las fechas con margen suficiente para que todos los participantes puedan responder dentro de cada ventana, especialmente en estudios con alta carga de seguimiento.',
  },
  WITHIN_SUBJECTS: {
    accent: '#F472B6', titleColor: '#EC4899', tipColor: '#EC489999',
    title: 'Diseño Intra-sujeto (Within-Subjects)',
    intro: <>Los <strong>mismos participantes</strong> pasan por <strong>todas las condiciones</strong> experimentales, cada una representada por una fase.
      Al exponer a todos al mismo conjunto de condiciones se eliminan las diferencias individuales como variable de confusión.</>,
    items: [
      <><strong>Al menos 2 fases</strong>, una por condición experimental (ej. {'"'}Condición A — con música{'"'}, {'"'}Condición B — en silencio{'"'}).</>,
      <>No necesitas crear grupos. El sistema asigna automáticamente a cada participante una <strong>secuencia rotada</strong> de condiciones al inscribirse.</>,
      <>La rotación sigue el esquema participante 1 → A-B-C, participante 2 → B-C-A, participante 3 → C-A-B, etc. Reduce algunos efectos de posición, pero <strong>no garantiza contrabalanceo completo</strong> ni equilibrio del arrastre.</>,
      <>Puedes consultar la secuencia asignada a cada participante en la pestaña <strong>Participantes</strong>.</>,
    ],
    tip: 'Consejo: asegúrate de que haya suficiente tiempo o separación entre condiciones para evitar el efecto de arrastre (carry-over effect), especialmente si las condiciones implican aprendizaje o fatiga.',
  },
  MIXED_SUBJECTS: {
    accent: '#22D3EE', titleColor: '#22D3EE', tipColor: '#22D3EE99',
    title: 'Diseño mixto entre/intra sujeto',
    intro: <>Cada participante pertenece a <strong>un brazo</strong> y recorre <strong>todas las condiciones intra-sujeto</strong> en una secuencia asignada dentro de ese brazo.</>,
    items: [
      <><strong>Dos o más grupos</strong>, que forman el factor entre sujetos.</>,
      <><strong>Una o más fases</strong>, que representan momentos de medición y reutilizan sus preguntas en cada condición.</>,
      <>Configura el factor intra-sujeto, sus condiciones, el método de contrabalanceo y la semilla en la pestaña <strong>Diseño mixto</strong>.</>,
      <>La plataforma genera eventos fase × condición y conserva la secuencia exacta asignada a cada inscripción.</>,
    ],
    tip: 'Williams equilibra posición y arrastre de primer orden; usa orden fijo sólo cuando el protocolo lo justifique.',
  },
  FACTORIAL: {
    accent: '#F59E0B', titleColor: '#F59E0B', tipColor: '#F59E0B99',
    title: 'Diseño factorial entre sujetos',
    intro: <>Entre dos y cuatro factores manipulados forman una matriz de celdas. Cada participante pertenece a una sola combinación de niveles.</>,
    items: [
      <>Define los factores y sus niveles en la pestaña <strong>Factorial</strong>; su producto cartesiano se genera automáticamente.</>,
      <>Usa una fase común si todas las celdas responden el mismo instrumento, o fases específicas si su recorrido difiere.</>,
      <>La asignación automática mantiene las celdas equilibradas y usa una semilla reproducible para desempatar.</>,
      <>El análisis ofrece efectos marginales por factor e interacciones descriptivas entre todos los pares de factores.</>,
    ],
    tip: 'Interpreta primero la interacción: un efecto principal puede ocultar que el efecto de un factor cambia según el nivel del otro.',
  },
}

export default function DesignTypeBanner({ designType }) {
  const content = BANNER_CONTENT[designType]
  if (!content) return null

  return (
    <div style={{ marginBottom: 20, padding: '16px 20px', background: content.accent + '10', borderRadius: 10, border: `1px solid ${content.accent}33` }}>
      <div style={{ fontWeight: 600, fontSize: 13, color: content.titleColor, marginBottom: 8 }}>
        {content.title}
      </div>
      <div style={{ fontSize: 13, color: 'var(--muted)', lineHeight: 1.6 }}>
        {content.intro}
      </div>
      <div style={{ marginTop: 10, fontSize: 13, color: 'var(--muted)', lineHeight: 1.7 }}>
        <strong style={{ color: 'var(--fg)' }}>Qué necesitas configurar:</strong>
        <ul style={{ margin: '4px 0 0 0', paddingLeft: 20 }}>
          {content.items.map((item, i) => <li key={i}>{item}</li>)}
        </ul>
      </div>
      <div style={{ marginTop: 10, fontSize: 12, color: content.tipColor }}>
        {content.tip}
      </div>
    </div>
  )
}
