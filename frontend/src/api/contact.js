import api from './client'

export const sendContactMessage = (data) =>
  api.post('/contact', data).then((r) => r.data)
