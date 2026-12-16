/**
 * Backend API istemcisi. Tüm istekler /api altına gider (geliştirmede Vite proxy'si,
 * Docker'da nginx backend'e yönlendirir). JWT her isteğe eklenir.
 */

const TOKEN_KEY = 'opsflow.session'

export class ApiError extends Error {
  constructor(status, message, fieldErrors) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    // Doğrulama hatalarında alan bazlı mesajlar: { title: "Boş olamaz." }
    this.fieldErrors = fieldErrors || {}
  }
}

// Oturum süresi dolduğunda (401) AuthProvider'a haber verilir
const unauthorizedListeners = new Set()

export function onUnauthorized(listener) {
  unauthorizedListeners.add(listener)
  return () => unauthorizedListeners.delete(listener)
}

export function loadSession() {
  try {
    const session = JSON.parse(localStorage.getItem(TOKEN_KEY))
    if (session?.accessToken && session.expiresAt > Date.now()) {
      return session
    }
  } catch {
    // Bozuk kayıt: yok sayılır
  }
  localStorage.removeItem(TOKEN_KEY)
  return null
}

export function saveSession(session) {
  if (session) {
    localStorage.setItem(TOKEN_KEY, JSON.stringify(session))
  } else {
    localStorage.removeItem(TOKEN_KEY)
  }
}

// Backend başka bir adresteyse (ör. canlı demoda Vercel + Render) VITE_API_URL ile verilir.
// Boşsa istekler aynı adrese gider (geliştirmede Vite proxy'si, Docker'da nginx).
const API_BASE = (import.meta.env.VITE_API_URL || '').replace(/\/+$/, '')

function buildUrl(path, params) {
  const url = new URL(`/api${path}`, window.location.origin)
  Object.entries(params || {}).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      url.searchParams.set(key, value)
    }
  })
  return API_BASE + url.pathname + url.search
}

export async function request(path, { method = 'GET', params, body, signal } = {}) {
  const session = loadSession()
  const headers = { Accept: 'application/json' }
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
  }
  if (session) {
    headers.Authorization = `Bearer ${session.accessToken}`
  }

  let response
  try {
    response = await fetch(buildUrl(path, params), {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      signal,
    })
  } catch (error) {
    if (error.name === 'AbortError') {
      throw error
    }
    throw new ApiError(0, 'Sunucuya ulaşılamıyor. Backend çalışıyor mu?')
  }

  if (response.status === 204) {
    return null
  }

  const data = await response.json().catch(() => null)

  if (!response.ok) {
    if (response.status === 401 && session) {
      unauthorizedListeners.forEach((listener) => listener())
    }
    throw new ApiError(
      response.status,
      data?.message || defaultMessage(response.status),
      data?.errors,
    )
  }
  return data
}

function defaultMessage(status) {
  switch (status) {
    case 401:
      return 'Oturumunuzun süresi doldu. Lütfen tekrar giriş yapın.'
    case 403:
      return 'Bu işlem için yetkiniz yok.'
    case 404:
      return 'Kayıt bulunamadı.'
    default:
      return `Beklenmeyen bir hata oluştu (HTTP ${status}).`
  }
}

export const api = {
  get: (path, params) => request(path, { params }),
  post: (path, body) => request(path, { method: 'POST', body }),
  put: (path, body) => request(path, { method: 'PUT', body }),
  patch: (path, body) => request(path, { method: 'PATCH', body }),
  delete: (path) => request(path, { method: 'DELETE' }),
}
