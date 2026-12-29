import axios from 'axios'
import { clearAuthToken, getAuthToken } from './authToken'

const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || '/api/v1',
})

api.interceptors.request.use((config) => {
  const token = getAuthToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      clearAuthToken()
      window.location.href = '/login'
    }
    if (error.response?.status === 403) {
      window.location.href = '/dashboard'
    }
    return Promise.reject(error)
  }
)

export default api
