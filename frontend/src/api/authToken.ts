// Keep the bearer token only for the current tab session. It is intentionally
// not persisted in localStorage, where any injected script could read it later.
let token: string | null = null

export const setAuthToken = (value: string): void => { token = value }
export const getAuthToken = (): string | null => token
export const clearAuthToken = (): void => { token = null }
