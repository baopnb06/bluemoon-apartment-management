// Shared JWT state for the router and the API client.
export type Role = 'ROLE_ADMIN' | 'ROLE_USER'
export type Session = { role: Role; sub: string; exp: number }
const event = 'bluemoon-session'

export function readSession(token = localStorage.getItem('token')): Session | null {
  try {
    const encoded = token?.split('.')[1]
    if (!encoded) return null
    const bytes = Uint8Array.from(atob(encoded.replace(/-/g, '+').replace(/_/g, '/')), (value) => value.charCodeAt(0))
    const { sub, role, exp } = JSON.parse(new TextDecoder().decode(bytes))
    if ((role === 'ROLE_ADMIN' || role === 'ROLE_USER') && typeof sub === 'string' &&
        typeof exp === 'number' && exp * 1000 > Date.now()) {
      return { sub, role, exp }
    }
  } catch {
    return null
  }
  return null
}

export function setSession(token: string | null) {
  if (token) localStorage.setItem('token', token)
  else localStorage.removeItem('token')
  window.dispatchEvent(new Event(event))
}

export function subscribeSession(listener: () => void) {
  window.addEventListener(event, listener)
  window.addEventListener('storage', listener)
  return () => {
    window.removeEventListener(event, listener)
    window.removeEventListener('storage', listener)
  }
}

export function homeFor(role: Role) {
  return role === 'ROLE_ADMIN' ? '/admin/data-tables' : '/user/profile'
}
