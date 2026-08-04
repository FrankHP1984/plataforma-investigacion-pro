import api from './client'

const base = experimentId => `/experiments/${experimentId}/ethics-reviews`

export const getEthicsReviews = experimentId =>
  api.get(base(experimentId)).then(response => response.data)

export const recordEthicsReview = (experimentId, data) =>
  api.post(base(experimentId), data).then(response => response.data)
