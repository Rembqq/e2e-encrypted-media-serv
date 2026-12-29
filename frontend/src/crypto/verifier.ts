export async function createVerifier(key: CryptoKey): Promise<string> {
  const data = crypto.getRandomValues(new Uint8Array(32))
  const nonce = crypto.getRandomValues(new Uint8Array(12))

  const encrypted = await crypto.subtle.encrypt(
    { name: 'AES-GCM', iv: nonce },
    key,
    data
  )

  const combined = new Uint8Array([...nonce, ...new Uint8Array(encrypted)])

  return btoa(String.fromCharCode(...combined))
}

export async function verifyKey(key: CryptoKey, verifier: string): Promise<boolean> {
  try {
    const combined = Uint8Array.from(atob(verifier), c => c.charCodeAt(0))

    if (combined.length !== 60) return false

    const nonce = combined.slice(0, 12)
    const encrypted = combined.slice(12)

    const decrypted = await crypto.subtle.decrypt(
      { name: 'AES-GCM', iv: nonce },
      key,
      encrypted
    )

    return decrypted.byteLength === 32
  } catch {
    return false
  }
}