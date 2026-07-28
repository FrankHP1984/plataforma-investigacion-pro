import api from './client'

// Fase 4 (escalas y fiabilidad): agrupar preguntas SCALE en una escala psicométrica para poder
// calcular alfa de Cronbach vía statsApi.getExperimentReliability. Solo puede crearse/borrarse
// mientras el experimento está en DRAFT (el backend lo valida igual que grupos/fases/preguntas).
export const getScales = (experimentId) =>
  api.get(`/experiments/${experimentId}/scales`).then((r) => r.data)

export const createScale = (experimentId, data) =>
  api.post(`/experiments/${experimentId}/scales`, data).then((r) => r.data)

export const deleteScale = (scaleId) =>
  api.delete(`/experiments/scales/${scaleId}`).then((r) => r.data)
