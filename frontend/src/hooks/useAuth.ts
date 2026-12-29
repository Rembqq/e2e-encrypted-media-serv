import { clearMasterKey } from '@/crypto/keyStore'
import { clearAuthToken, getAuthToken } from '@/api/authToken'

export function useAuth() {
  const token = getAuthToken()

  const isAuthenticated = !!token

  const getUsername = (): string | null => {
    if (!token) return null
    try {
      const payload = JSON.parse(atob(token.split('.')[1]))
      return payload.sub ?? null
    } catch {
      return null
    }
  }

  const logout = () => {
    clearAuthToken()
    clearMasterKey()
    window.location.href = '/login'
  }

  return { isAuthenticated, getUsername, logout }
}
