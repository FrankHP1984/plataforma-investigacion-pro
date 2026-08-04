import api from './client'

const base = (experimentId) => `/experiments/${experimentId}/documentation`

export const getIdentification = (experimentId) =>
  api.get(`${base(experimentId)}/identification`).then(response => response.data)

export const updateIdentification = (experimentId, data) =>
  api.put(`${base(experimentId)}/identification`, data).then(response => response.data)

export const getConsentVersions = (experimentId) =>
  api.get(`${base(experimentId)}/consent/versions`).then(response => response.data)

export const getConsentCoverage = (experimentId) =>
  api.get(`${base(experimentId)}/consent/coverage`).then(response => response.data)

export const getConsentWithdrawals = (experimentId) =>
  api.get(`${base(experimentId)}/consent/withdrawals`).then(response => response.data)

export const publishConsentVersion = (experimentId, data) =>
  api.post(`${base(experimentId)}/consent/versions`, data).then(response => response.data)
