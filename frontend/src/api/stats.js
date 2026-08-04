import api from './client'

// Pestaña "Resumen": descriptivos por pregunta (media/mediana/DE o frecuencias, según el tipo)
// y calidad de dato (attention checks), calculados en el backend — nunca en el cliente.
export const getExperimentOverviewStats = (experimentId) =>
  api.get(`/experiments/${experimentId}/stats/overview`).then((r) => r.data)

// Pestaña "Comparaciones": t-test/ANOVA/TOST según el tipo de diseño. El propio backend decide
// si aplica (applicable/reason) — el frontend nunca lo infiere a partir del designType.
export const getExperimentComparisons = (experimentId) =>
  api.get(`/experiments/${experimentId}/stats/comparisons`).then((r) => r.data)

export const getMixedAnalysis = (experimentId) =>
  api.get(`/experiments/${experimentId}/stats/mixed`).then((r) => r.data)

// Pestaña "Fiabilidad": alfa de Cronbach, correlación ítem-total y puntuación compuesta por cada
// escala definida (ver api/scales.js). applicable=false si el investigador aún no definió ninguna.
export const getExperimentReliability = (experimentId) =>
  api.get(`/experiments/${experimentId}/stats/reliability`).then((r) => r.data)

// Pestaña "Relaciones": correlación de Pearson + regresión bivariada entre cada par de preguntas
// numéricas/escala. No depende del designType (a diferencia de comparisons); el backend decide
// aplicabilidad igual que el resto (applicable/reason).
export const getExperimentRelationships = (experimentId) =>
  api.get(`/experiments/${experimentId}/stats/relationships`).then((r) => r.data)

// Pestaña "Cualitativo": frecuencia de palabras (stopwords en español ya filtradas) y longitud
// media de respuesta por cada pregunta de texto libre. Calculado en el backend, nunca en cliente.
export const getExperimentQualitative = (experimentId) =>
  api.get(`/experiments/${experimentId}/stats/qualitative`).then((r) => r.data)

// Pestaña "Longitudinal": media/DE por fase (oleada) + tendencia. Solo aplica a diseños
// LONGITUDINAL; el backend decide (applicable/reason), el frontend no mira designType.
export const getExperimentLongitudinal = (experimentId) =>
  api.get(`/experiments/${experimentId}/stats/longitudinal`).then((r) => r.data)

// Pestaña "Potencia": tamaño de muestra recomendado (aproximación de Cohen) vs. actual, por cada
// comparación ya calculada en /stats/comparisons.
export const getExperimentPower = (experimentId) =>
  api.get(`/experiments/${experimentId}/stats/power`).then((r) => r.data)

// Informe de texto en estilo APA: da formato a todo lo ya calculado por el resto de endpoints de
// /stats (no recalcula nada), pensado para exportar/pegar en un apartado de Resultados.
export const getExperimentReport = (experimentId) =>
  api.get(`/experiments/${experimentId}/stats/report`).then((r) => r.data)
