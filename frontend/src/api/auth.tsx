import api from './axios'

export interface AuthRequest {
  username: string
  password: string
}

export interface AuthResponse {
  token: string
}

export const register = async (data: AuthRequest): Promise<AuthResponse> => {
  const response = await api.post<AuthResponse>('/auth/register', data)
  return response.data
}

export const login = async (data: AuthRequest): Promise<AuthResponse> => {
  const response = await api.post<AuthResponse>('/auth/login', data)
  return response.data
}

export const getEncryptionSalt = async (): Promise<string> => {
  const response = await api.get<{ salt: string }>('/auth/encryption-salt')
  return response.data.salt
}

export const getEncryptionVerifier = async (): Promise<string | null> => {
  const response = await api.get<{ verifier: string | null }>(
    '/auth/encryption-verifier'
  )
  return response.data.verifier
}

export const saveEncryptionVerifier = async (verifier: string): Promise<void> => {
  await api.put('/auth/encryption-verifier', { verifier })
}
