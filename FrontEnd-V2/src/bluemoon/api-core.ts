import axios from 'axios'
import { QueryClient } from '@tanstack/react-query'
import { setSession, subscribeSession } from './session'
import { parseBusinessJson } from './json'

export const queryClient = new QueryClient({
  defaultOptions: { queries: { retry: false, staleTime: 0 }, mutations: { retry: false } },
})

const apiOrigin = (import.meta.env.VITE_API_ORIGIN || '').replace(/\/$/, '')
const baseURL = apiOrigin + '/api'
const businessKey = ['business']
export const transport = axios.create({
  baseURL,
  timeout: 30_000,
  transformResponse: [(data: unknown) => {
    if (typeof data !== 'string' || !/^\s*(\[|\{)/.test(data)) return data
    try {
      return parseBusinessJson(data)
    } catch {
      return data
    }
  }],
})

function expireSession() {
  const demo = /^\/demo-payment\/([A-Za-z0-9_-]{43})$/.exec(location.pathname)
  setSession(null)
  location.replace(demo ? `/auth/sign-in?demoToken=${demo[1]}` : '/auth/sign-in')
}

transport.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token && !config.url?.startsWith('/auth/')) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

transport.interceptors.response.use((response) => response, (failure) => {
  const config = failure.config
  const token = localStorage.getItem('token')
  if (failure.response?.status === 401 && token && config?.headers?.Authorization === `Bearer ${token}`) {
    expireSession()
  }
  return Promise.reject(failure)
})

// The original OTP and export flows rely on status codes, response headers and
// session cookies. Use the same origin and session handling for those requests.
export async function businessFetch(resource: string, options: RequestInit = {}) {
  const target = new URL(resource, location.origin)
  const allowedOrigin = apiOrigin ? new URL(apiOrigin, location.origin).origin : location.origin
  if (target.origin !== allowedOrigin || !target.pathname.startsWith('/api/')) {
    throw new Error('Đường dẫn API không hợp lệ.')
  }
  const publicEndpoint = target.pathname.startsWith('/api/auth/')
  const token = localStorage.getItem('token')
  const headers = new Headers(options.headers)
  if (!publicEndpoint && token) headers.set('Authorization', `Bearer ${token}`)
  const response = await fetch(target, { ...options, headers })
  if (!publicEndpoint && response.status === 401 && token && token === localStorage.getItem('token')) expireSession()
  if (!publicEndpoint && response.ok && options.method && !/^(GET|HEAD)$/i.test(options.method)) {
    void queryClient.invalidateQueries({ queryKey: businessKey })
  }
  return response
}

let currentToken = localStorage.getItem('token')
subscribeSession(() => {
  const token = localStorage.getItem('token')
  if (token !== currentToken) {
    currentToken = token
    queryClient.clear()
  }
})

export function errorMessage(error: unknown, fallback = 'Không thể kết nối. Vui lòng thử lại.') {
  if (!axios.isAxiosError(error)) return fallback
  const data = error.response?.data
  if (error.response?.status === 401) return 'Tên đăng nhập hoặc mật khẩu không đúng.'
  if (error.response?.status === 403) return 'Bạn không có quyền thực hiện thao tác này.'
  if (data && typeof data === 'object') return data.detail || data.message || fallback
  return typeof data === 'string' && data && !data.trimStart().startsWith('<') ? data : fallback
}
