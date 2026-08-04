import api from './client'

export const getAllocationPlan = experimentId =>
  api.get(`/allocation/experiments/${experimentId}`).then(r => r.data)

export const configureAllocationPlan = (experimentId, data) =>
  api.post(`/allocation/experiments/${experimentId}`, data).then(r => r.data)

export const simulateAllocationPlan = experimentId =>
  api.post(`/allocation/experiments/${experimentId}/simulate`).then(r => r.data)

export const lockAllocationPlan = experimentId =>
  api.post(`/allocation/experiments/${experimentId}/lock`).then(r => r.data)
