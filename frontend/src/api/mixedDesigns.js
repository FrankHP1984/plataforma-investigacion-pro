import api from './client'

export const getMixedDesign = (experimentId) =>
  api.get(`/mixed-designs/experiments/${experimentId}`).then(r => r.data)

export const configureMixedDesign = (experimentId, data) =>
  api.put(`/mixed-designs/experiments/${experimentId}`, data).then(r => r.data)

export const getEnrollmentEvents = (enrollmentId) =>
  api.get(`/mixed-designs/enrollments/${enrollmentId}/events`).then(r => r.data)
