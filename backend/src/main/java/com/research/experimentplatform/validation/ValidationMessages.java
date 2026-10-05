package com.research.experimentplatform.validation;

/**
 * Mensajes de validación centralizados en español, para evitar redacciones distintas
 * de la misma regla repartidas entre varios Services y DTOs.
 */
public final class ValidationMessages {

    private ValidationMessages() {
    }

    // --- Fechas (genérico, reusado por Experiment y Phase) ---
    public static final String FECHA_FIN_POSTERIOR_A_INICIO =
            "La fecha de fin debe ser posterior a la fecha de inicio";
    public static final String FECHA_FIN_NO_PASADO = "La fecha de fin no puede estar en el pasado";
    public static final String FECHA_INICIO_NO_PASADO = "La fecha de inicio no puede estar en el pasado";

    // --- Experiment ---
    public static final String EXPERIMENTO_NO_ENCONTRADO = "Experiment not found";
    public static final String EXPERIMENTO_FECHAS_INMUTABLES_FINALIZADO = "No se pueden cambiar las fechas de un experimento finalizado";
    public static final String EXPERIMENTO_FECHA_INICIO_INMUTABLE_ACTIVO = "No se puede cambiar la fecha de inicio de un experimento activo";
    public static final String EXPERIMENTO_DRAFT_SOLO_ACTIVAR = "Un experimento en borrador solo puede activarse";
    public static final String EXPERIMENTO_ACTIVE_SOLO_FINALIZAR = "Un experimento activo solo puede finalizarse";
    public static final String EXPERIMENTO_FINALIZADO_INMUTABLE = "No se puede cambiar el estado de un experimento finalizado";
    public static final String EXPERIMENTO_SOLO_ACTIVOS_SE_FINALIZAN = "Only active experiments can be finished";
    public static final String EXPERIMENTO_ACTIVO_NO_SE_ELIMINA = "Cannot delete an active experiment. Finish it first.";
    public static final String ESTRUCTURA_SOLO_EDITABLE_EN_DRAFT =
            "La estructura del experimento (fases, grupos, tipo de diseño) solo puede modificarse mientras está en borrador";

    public static String cantidadFasesTransversal(int actuales) {
        return "Un diseño transversal (Cross-Sectional) requiere exactamente 1 fase. Actualmente tiene " + actuales + ".";
    }

    public static String cantidadFasesPretestPosttest(int actuales) {
        return "Un diseño Pretest-Postest requiere exactamente 2 fases (pretest y postest). Actualmente tiene " + actuales + ".";
    }

    public static String cantidadFasesLongitudinal(int actuales) {
        return "Un diseño longitudinal requiere al menos 2 fases. Actualmente tiene " + actuales + ".";
    }

    public static final String LONGITUDINAL_TODAS_LAS_FASES_CON_FECHA = "En un diseño longitudinal todas las fases deben tener fecha de inicio configurada.";

    public static String cantidadFasesWithinSubjects(int actuales) {
        return "Un diseño intra sujeto requiere al menos 2 fases (condiciones). Actualmente tiene " + actuales + ".";
    }

    public static String cantidadGruposBetweenSubjects(int actuales) {
        return "Un diseño entre grupos requiere al menos 2 grupos. Actualmente tiene " + actuales + ".";
    }

    public static final String BETWEEN_SUBJECTS_TODOS_LOS_GRUPOS_CON_FASE = "En un diseño entre grupos cada grupo debe tener al menos una fase asignada.";

    public static String faseSinPreguntas(String nombreFase) {
        return "La fase '" + nombreFase + "' no tiene ninguna pregunta configurada. Añade al menos una antes de activar el experimento.";
    }

    public static String faseQuedaFueraDelNuevoRango(String nombreFase) {
        return "La fase '" + nombreFase + "' quedaría fuera del nuevo rango de fechas del experimento. "
                + "Ajusta las fechas de la fase antes de reducir el rango del experimento.";
    }

    public static String ordenCronologicoInconsistente(String nombreFase) {
        return "El orden de las fases no coincide con sus fechas: la fase '" + nombreFase
                + "' tiene una fecha de inicio anterior a la de una fase con orden menor.";
    }

    // --- Phase ---
    public static String ordenFaseDuplicado(int orden) {
        return "Ya existe una fase con el orden " + orden + " en este experimento";
    }

    public static String fasesSolapadas(String nombreFaseExistente) {
        return "Las fechas de la fase se solapan con la fase existente '" + nombreFaseExistente + "'";
    }

    public static String faseFueraDeRangoInicio(String fechaExperimento) {
        return "La fecha de inicio de la fase no puede ser anterior a la del experimento (" + fechaExperimento + ")";
    }

    public static String faseFueraDeRangoFin(String fechaExperimento) {
        return "La fecha de fin de la fase no puede ser posterior a la del experimento (" + fechaExperimento + ")";
    }

    public static final String PRETEST_POSTTEST_FECHA_FIN_OBLIGATORIA =
            "En un diseño Pretest-Postest la fecha de finalización de la fase es obligatoria, para evitar solapamientos entre pretest y postest.";

    public static final String FASE_ABIERTA_DEBE_SER_LA_ULTIMA =
            "Solo la última fase de la secuencia puede quedar sin fecha de finalización. Añade una fecha de fin o cambia el orden de las fases.";

    // --- Question ---
    public static final String MULTIPLE_CHOICE_MIN_OPCIONES = "Las preguntas de opción múltiple deben tener al menos 2 opciones";
    public static final String SCALE_REQUIERE_MIN_Y_MAX = "Las preguntas de escala deben definir un valor mínimo y máximo";

    // --- Response ---
    public static final String ENROLLMENT_NO_ACTIVO = "La inscripción no está activa";
    public static final String PREGUNTA_NO_PERTENECE_AL_EXPERIMENTO = "La pregunta no pertenece al experimento de esta inscripción";
    public static final String FASE_NO_HA_EMPEZADO = "Esta fase aún no ha comenzado";
    public static final String FASE_YA_TERMINO = "Esta fase ya ha finalizado";
    public static final String FASE_NO_PERTENECE_AL_GRUPO = "Esta fase no pertenece a tu grupo asignado";
    public static final String RESPUESTA_YA_ENVIADA = "Esta respuesta ya fue enviada. Las respuestas no pueden modificarse.";
    public static final String TEXTO_REQUERIDO = "Se requiere un valor de texto para esta pregunta";
    public static final String OPCION_REQUERIDA = "Debes seleccionar una opción para esta pregunta";
    public static final String VALOR_NUMERICO_REQUERIDO = "Se requiere un valor numérico para esta pregunta";
    public static final String VALOR_BOOLEANO_REQUERIDO = "Se requiere un valor booleano para esta pregunta";

    public static String faseAnteriorIncompleta(String nombreFaseAnterior) {
        return "Debes completar la fase '" + nombreFaseAnterior + "' antes de acceder a esta fase.";
    }

    public static String inscripcionIncompleta(String nombreFase) {
        return "No puedes completar la inscripción: la fase '" + nombreFase
                + "' todavía no tiene todas sus preguntas respondidas.";
    }

    public static String condicionAnteriorIncompleta(String nombreCondicionAnterior) {
        return "Debes completar '" + nombreCondicionAnterior + "' antes de acceder a esta condición.";
    }

    public static String opcionInvalida(String opcion, String opcionesValidas) {
        return "Opción '" + opcion + "' no válida. Las opciones válidas son: " + opcionesValidas;
    }

    public static String valorPorDebajoDelMinimo(int minimo) {
        return "El valor está por debajo del mínimo: " + minimo;
    }

    public static String valorPorEncimaDelMaximo(int maximo) {
        return "El valor está por encima del máximo: " + maximo;
    }

    // --- Enrollment ---
    public static String transicionEnrollmentNoPermitida(Object actual, Object nuevo) {
        return "Transición de estado no permitida: de " + actual + " a " + nuevo;
    }

    // --- Invitation ---
    public static final String INVITACION_YA_ACEPTADA = "Esta invitación ya ha sido aceptada";
    public static final String INVITACION_RECHAZADA = "Esta invitación ha sido rechazada";
    public static final String INVITACION_EXPIRADA = "Esta invitación ha expirado";

    // --- DTOs (Jakarta Validation) ---
    public static final String TITULO_OBLIGATORIO = "El título es obligatorio";
    public static final String TITULO_MAX_255 = "El título no puede superar los 255 caracteres";
    public static final String TITULO_ENTRE_1_Y_255 = "El título debe tener entre 1 y 255 caracteres";
    public static final String DESCRIPCION_MAX_2000 = "La descripción no puede superar los 2000 caracteres";
    public static final String TIPO_DISENO_OBLIGATORIO = "El tipo de diseño es obligatorio";
    public static final String CONSENT_TEXT_MAX_5000 = "El texto de consentimiento no puede superar los 5000 caracteres";
    public static final String DEBRIEFING_TEXT_MAX_5000 = "El texto de desengaño no puede superar los 5000 caracteres";

    public static final String NOMBRE_FASE_OBLIGATORIO = "El nombre de la fase es obligatorio";
    public static final String NOMBRE_FASE_MAX_100 = "El nombre de la fase no puede superar los 100 caracteres";
    public static final String ORDEN_FASE_OBLIGATORIO = "El orden de la fase es obligatorio";
    public static final String ORDEN_FASE_MINIMO_1 = "El orden de la fase debe ser al menos 1";
    public static final String DEPENDENCIA_FASE_DUPLICADA = "Una fase no puede repetir la misma dependencia";
    public static final String DEPENDENCIA_FASE_PROPIA = "Una fase no puede depender de si misma";
    public static final String DEPENDENCIA_OTRO_EXPERIMENTO = "Todas las dependencias deben pertenecer al mismo experimento";
    public static final String DEPENDENCIA_CICLICA = "Las dependencias entre fases no pueden formar ciclos";
    public static final String DEPENDENCIA_GRUPO_INCOMPATIBLE = "Una fase solo puede depender de fases comunes o de su mismo grupo";
    public static final String DEPENDENCIA_ORDEN_INVALIDO = "Una dependencia debe tener un orden anterior al de la fase dependiente";
    public static final String MEDICION_DUPLICADA_EN_GRUPO = "Un mismo grupo no puede tener dos fases con la misma clave de medicion";

    public static final String TEXTO_PREGUNTA_OBLIGATORIO = "El texto de la pregunta es obligatorio";
    public static final String TEXTO_PREGUNTA_MAX_1000 = "El texto de la pregunta no puede superar los 1000 caracteres";
    public static final String TIPO_PREGUNTA_OBLIGATORIO = "El tipo de pregunta es obligatorio";
    public static final String ORDEN_PREGUNTA_OBLIGATORIO = "El orden de la pregunta es obligatorio";
    public static final String ORDEN_PREGUNTA_MINIMO_1 = "El orden de la pregunta debe ser al menos 1";
    public static final String MIN_VALUE_MENOR_QUE_MAX_VALUE = "El valor mínimo debe ser menor que el valor máximo";

    public static final String NOMBRE_GRUPO_OBLIGATORIO = "El nombre del grupo es obligatorio";
    public static final String NOMBRE_GRUPO_MAX_100 = "El nombre del grupo no puede superar los 100 caracteres";
    public static final String DESCRIPCION_GRUPO_MAX_500 = "La descripción no puede superar los 500 caracteres";
    public static final String COLOR_MAX_20 = "El color no puede superar los 20 caracteres";

    public static final String EMAIL_OBLIGATORIO = "El correo electrónico es obligatorio";
    public static final String EMAIL_INVALIDO = "Debe ser un correo electrónico válido";

    public static final String CONSENTIMIENTO_OBLIGATORIO = "Debes aceptar el consentimiento informado para participar";
    public static final String EXPERIMENTO_ID_OBLIGATORIO = "El identificador del experimento es obligatorio";
    public static final String PREGUNTA_ID_OBLIGATORIO = "El identificador de la pregunta es obligatorio";
    public static final String BIO_MAX_500 = "La biografía no puede superar los 500 caracteres";

    // --- MeasurementScale (Fase 4: escalas y fiabilidad) ---
    public static final String NOMBRE_ESCALA_OBLIGATORIO = "El nombre de la escala es obligatorio";
    public static final String NOMBRE_ESCALA_MAX_200 = "El nombre de la escala no puede superar los 200 caracteres";
    public static final String ESCALA_MINIMO_2_ITEMS = "Una escala debe tener al menos 2 ítems (preguntas)";
    public static final String ESCALA_NO_ENCONTRADA = "Measurement scale not found";

    public static String itemPreguntaNoEncontrada(Long questionId) {
        return "La pregunta con id " + questionId + " no existe en este experimento";
    }

    public static String itemDebeSerTipoScale(Long questionId) {
        return "La pregunta con id " + questionId + " no es de tipo SCALE y no puede formar parte de una escala de fiabilidad";
    }

    public static final String ESCALA_ITEMS_DUPLICADOS = "Una escala no puede contener la misma pregunta más de una vez";

    // --- Organization (Fase A: organizaciones y equipos de investigadores) ---
    public static final String NOMBRE_ORGANIZACION_OBLIGATORIO = "El nombre de la organización es obligatorio";
    public static final String NOMBRE_ORGANIZACION_MAX_300 = "El nombre de la organización no puede superar los 300 caracteres";
    public static final String TIPO_ORGANIZACION_OBLIGATORIO = "El tipo de organización es obligatorio";
    public static final String ORGANIZACION_NO_ENCONTRADA = "Organization not found";
    public static final String ORGANIZACION_PADRE_NO_ENCONTRADA = "La organización padre indicada no existe";
    public static final String ORGANIZACION_RETIRADA =
            "Esta organización se ha retirado del catálogo";
    public static final String ORGANIZACION_ROR_ID_DUPLICADO = "Ya existe una organización con ese ror_id";

    // --- Equipo de investigacion (Fase C) ---
    public static final String COLABORADOR_NO_ENCONTRADO = "Collaborator not found";
    public static final String COLABORADOR_EMAIL_OBLIGATORIO = "El correo del investigador es obligatorio";
    public static final String COLABORADOR_ROL_OBLIGATORIO = "El rol del colaborador es obligatorio";
    public static final String COLABORADOR_NO_PERTENECE_AL_EXPERIMENTO =
            "Ese colaborador no pertenece a este experimento";
    public static final String COLABORADOR_YA_INVITADO =
            "Ese investigador ya forma parte del equipo o tiene una invitación pendiente";
    public static final String COLABORADOR_NO_PUEDES_INVITARTE =
            "No puedes invitarte a ti mismo: ya formas parte del equipo";
    public static final String COLABORADOR_ROL_PI_NO_INVITABLE =
            "El rol de investigador principal no se concede por invitación: se transfiere";
    public static final String COLABORADOR_PI_NO_PUEDE_ABANDONAR =
            "El investigador principal debe transferir su rol antes de abandonar el experimento";
    public static final String COLABORADOR_PI_NO_SE_EXPULSA =
            "No se puede expulsar al investigador principal; transfiere antes su rol";
    public static final String COLABORADOR_PI_NO_CAMBIA_DE_ROL =
            "El rol del investigador principal solo cambia transfiriéndolo";
    public static final String COLABORADOR_DEBE_ESTAR_ACTIVO =
            "Esa persona todavía no ha aceptado la invitación";
    public static final String COLABORADOR_TRANSFERENCIA_A_SI_MISMO =
            "Ya eres el investigador principal de este experimento";
    public static final String INVITACION_NO_PENDIENTE = "Esa invitación ya no está pendiente";
    public static final String INVITACION_NO_ES_TUYA = "Esa invitación no está dirigida a ti";

    // --- Afiliacion institucional (Fase D) ---
    public static final String AFILIACION_NO_ENCONTRADA = "Affiliation request not found";
    public static final String AFILIACION_ORGANIZACION_OBLIGATORIA = "Debes indicar la organización";
    public static final String AFILIACION_YA_SOLICITADA =
            "Este experimento ya está afiliado a esa organización o tiene una solicitud pendiente";
    public static final String AFILIACION_NO_PERTENECE_AL_EXPERIMENTO =
            "Esa solicitud de afiliación no pertenece a este experimento";
    public static final String AFILIACION_NO_PERTENECE_A_LA_ORGANIZACION =
            "Esa solicitud de afiliación no pertenece a esta organización";
    public static final String AFILIACION_YA_RESUELTA = "Esa solicitud de afiliación ya fue resuelta";
    public static final String AFILIACION_NO_ERES_ADMIN =
            "Solo un administrador de esa organización puede resolver sus afiliaciones";

    // --- Verificacion de entidades (V27) ---
    public static final String VERIFICACION_NO_ENCONTRADA = "Verification request not found";
    public static final String VERIFICACION_NO_ES_TUYA = "Esa solicitud de verificación no es tuya";
    public static final String VERIFICACION_CORREO_OBLIGATORIO = "Debes indicar tu correo institucional";
    public static final String VERIFICACION_CORREO_INVALIDO = "El correo institucional no es válido";
    public static final String VERIFICACION_CARGO_OBLIGATORIO = "Debes indicar tu cargo en la entidad";
    public static final String VERIFICACION_JUSTIFICACION_OBLIGATORIA =
            "Explica brevemente por qué representas a esta entidad";
    public static final String VERIFICACION_TEXTO_DEMASIADO_LARGO = "El texto supera la longitud máxima";
    public static final String VERIFICACION_NOTA_OBLIGATORIA = "Indica el motivo";
    public static final String VERIFICACION_ORGANIZACION_SIN_WEB =
            "Esta organización no tiene sitio web registrado, así que no podemos comprobar el dominio "
                    + "de tu correo institucional. Escríbenos desde el formulario de contacto.";
    public static final String VERIFICACION_DOMINIO_NO_COINCIDE =
            "El correo institucional debe pertenecer al dominio de la organización";
    public static final String VERIFICACION_YA_SOLICITADA =
            "Ya tienes una solicitud de verificación en curso para esta organización";
    public static final String VERIFICACION_YA_ERES_REPRESENTANTE =
            "Ya eres representante verificado de esta organización";
    public static final String VERIFICACION_NO_EDITABLE = "Esa solicitud ya no admite cambios";
    public static final String VERIFICACION_CORREO_YA_CONFIRMADO = "El correo institucional ya está confirmado";
    public static final String VERIFICACION_CODIGO_INCORRECTO = "El código no es correcto";
    public static final String VERIFICACION_CODIGO_CADUCADO = "El código ha caducado: pide uno nuevo";
    public static final String VERIFICACION_DEMASIADOS_INTENTOS =
            "Has superado el número de intentos: pide un código nuevo";
    public static final String VERIFICACION_REENVIO_DEMASIADO_PRONTO =
            "Espera un minuto antes de pedir otro código";
    public static final String VERIFICACION_DOCUMENTO_OBLIGATORIO = "Debes adjuntar el documento firmado";
    public static final String VERIFICACION_DOCUMENTO_NO_PDF = "El documento firmado debe ser un PDF";
    public static final String VERIFICACION_DOCUMENTO_DEMASIADO_GRANDE = "El documento no puede superar los 5 MB";
    public static final String VERIFICACION_NO_EN_REVISION = "Esa solicitud no está pendiente de revisión";
    public static final String VERIFICACION_NO_APROBADA = "Esa solicitud no está aprobada";
    public static final String VERIFICACION_SIN_DOCUMENTO = "Esa solicitud no tiene documento";

    // --- Logo de la organizacion ---
    public static final String LOGO_SOLO_REPRESENTANTES =
            "Solo un representante verificado de esta organización puede cambiar su logo";
    public static final String LOGO_ORGANIZACION_NO_VERIFICADA =
            "Solo las organizaciones verificadas pueden tener logo";
    public static final String LOGO_OBLIGATORIO = "Debes adjuntar una imagen";
    public static final String LOGO_FORMATO_NO_ADMITIDO = "El logo debe ser una imagen PNG, JPG o WebP";
    public static final String LOGO_DEMASIADO_GRANDE = "El logo no puede superar los 256 KB";
    public static final String LOGO_NO_ENCONTRADO = "Logo not found";

    // --- Panel de administracion ---
    public static final String ADMIN_MOTIVO_OBLIGATORIO = "Indica el motivo: quedará en el registro de administración";
    public static final String ADMIN_USUARIO_NO_ENCONTRADO = "User not found";
    public static final String ADMIN_NO_A_TI_MISMO = "No puedes aplicarte esta acción a ti mismo";
    public static final String ADMIN_ROL_NO_ASIGNABLE =
            "Desde el panel solo se puede alternar entre investigador, TESTER y ADMIN";
    public static final String ADMIN_PARTICIPANTE_NO_CAMBIA_ROL =
            "Las cuentas de participante no pueden cambiar de rol: tienen otro tipo de datos asociados";
    public static final String ADMIN_ROL_SIN_CAMBIO = "La cuenta ya tiene ese rol";
    public static final String ADMIN_TESTER_SOLO_STAGING =
            "El rol TESTER solo existe en el entorno de staging";
    public static final String ADMIN_ULTIMO_ADMIN = "No se puede retirar el rol al último ADMIN de la plataforma";
    public static final String ADMIN_SUSPENDER_ADMIN = "Para suspender a un ADMIN, quítale antes el rol";
    public static final String ADMIN_YA_SUSPENDIDA = "La cuenta ya está suspendida";
    public static final String ADMIN_NO_SUSPENDIDA = "La cuenta no está suspendida";
    public static final String ADMIN_CUENTA_SUSPENDIDA =
            "Tu cuenta está suspendida. Si crees que es un error, escríbenos a través del formulario de contacto.";
    public static final String ADMIN_ORGANIZACION_RETIRADA_NO_EDITABLE = "Esa organización está retirada";
    public static final String ADMIN_FUSION_MISMA_ORGANIZACION = "No se puede fusionar una organización consigo misma";
    public static final String ADMIN_JERARQUIA_CICLICA =
            "Esa organización padre crearía un ciclo en la jerarquía";
    public static final String ADMIN_ROR_DUPLICADO = "Ya hay otra organización con ese identificador ROR";
}
