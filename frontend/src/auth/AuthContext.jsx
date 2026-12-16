import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { api, loadSession, onUnauthorized, saveSession } from '../api/client'

const AuthContext = createContext(null)

/**
 * Oturum: JWT ve kullanıcı bilgisi localStorage'da tutulur.
 * Çıkış istemci tarafındadır (backend durumsuz JWT kullanır).
 */
export function AuthProvider({ children }) {
  const queryClient = useQueryClient()
  const [session, setSession] = useState(() => loadSession())
  const [expired, setExpired] = useState(false)

  const logout = useCallback(
    (reason) => {
      saveSession(null)
      setSession(null)
      setExpired(reason === 'expired')
      queryClient.clear()
    },
    [queryClient],
  )

  const startSession = useCallback((response) => {
    const next = {
      accessToken: response.accessToken,
      expiresAt: Date.now() + response.expiresIn * 1000,
      user: response.user,
    }
    saveSession(next)
    setExpired(false)
    setSession(next)
    return next.user
  }, [])

  const login = useCallback(
    async (email, password) => startSession(await api.post('/auth/login', { email, password })),
    [startSession],
  )

  // Canlı demo: şifresiz demo hesabı (backend'de DEMO_MODE açıksa çalışır)
  const demoLogin = useCallback(async () => startSession(await api.post('/auth/demo')), [startSession])

  // Backend 401 dönerse veya token'ın süresi dolarsa oturum kapanır
  useEffect(() => onUnauthorized(() => logout('expired')), [logout])

  useEffect(() => {
    if (!session) {
      return undefined
    }
    const timer = setTimeout(() => logout('expired'), session.expiresAt - Date.now())
    return () => clearTimeout(timer)
  }, [session, logout])

  const value = useMemo(() => {
    const role = session?.user?.role
    return {
      user: session?.user ?? null,
      isAuthenticated: Boolean(session),
      expired,
      login,
      demoLogin,
      logout,
      // Yetki kontrolü backend'de yapılır; arayüz yalnızca yetkisiz düğmeleri gizler
      isAdmin: role === 'ADMIN',
      canOperate: role === 'ADMIN' || role === 'OPERATOR',
    }
  }, [session, expired, login, demoLogin, logout])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) {
    throw new Error('useAuth, AuthProvider içinde kullanılmalı')
  }
  return context
}
