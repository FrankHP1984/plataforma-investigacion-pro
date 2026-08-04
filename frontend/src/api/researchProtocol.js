import api from './client'

const base = (experimentId) => `/experiments/${experimentId}/protocol`

export const getResearchProtocol = (experimentId) =>
  api.get(base(experimentId)).then(response => response.data)

export const createResearchProtocol = (experimentId, data) =>
  api.post(base(experimentId), data).then(response => response.data)

export const updateProtocolDraft = (experimentId, versionId, data) =>
  api.put(`${base(experimentId)}/versions/${versionId}`, data).then(response => response.data)

export const freezeProtocolVersion = (experimentId, versionId) =>
  api.post(`${base(experimentId)}/versions/${versionId}/freeze`).then(response => response.data)

export const createProtocolAmendment = (experimentId, data) =>
  api.post(`${base(experimentId)}/amendments`, data).then(response => response.data)
