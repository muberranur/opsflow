import { render } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { ThemeProvider } from '@mui/material/styles'
import { vi } from 'vitest'
import theme from '../theme'
import { AuthProvider } from '../auth/AuthContext'
import { NotifierProvider } from '../components/Notifier'

export const users = {
  admin: { id: 1, name: 'Ada Admin', email: 'admin@test.local', role: 'ADMIN', enabled: true },
  operator: { id: 2, name: 'Oya Operator', email: 'op@test.local', role: 'OPERATOR', enabled: true },
  viewer: { id: 3, name: 'Veli Viewer', email: 'viewer@test.local', role: 'VIEWER', enabled: true },
}

// Oturum açmış kullanıcıyı localStorage'a yazar (AuthProvider oradan okur)
export function signIn(user) {
  localStorage.setItem(
    'opsflow.session',
    JSON.stringify({ accessToken: 'test-token', expiresAt: Date.now() + 3_600_000, user }),
  )
}

/**
 * fetch'i sahte yanıtlarla değiştirir: { 'GET /api/dashboard/summary': body | (url) => body }
 * Eşleşmeyen istek 404 döner. Yapılan istekler calls dizisinde tutulur.
 */
export function mockApi(routes) {
  const calls = []
  global.fetch = vi.fn(async (input, init = {}) => {
    const method = init.method || 'GET'
    const url = new URL(input, 'http://localhost')
    calls.push({ method, path: url.pathname, query: url.search, body: init.body ? JSON.parse(init.body) : undefined })
    const handler = routes[`${method} ${url.pathname}`]
    if (handler === undefined) {
      return new Response(JSON.stringify({ status: 404, message: 'Kayıt bulunamadı.' }), { status: 404 })
    }
    const result = typeof handler === 'function' ? handler(url, init) : handler
    if (result instanceof Response) {
      return result
    }
    return new Response(JSON.stringify(result), { status: 200, headers: { 'Content-Type': 'application/json' } })
  })
  return calls
}

export function renderApp(ui, { route = '/', path = '*' } = {}) {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <ThemeProvider theme={theme}>
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={[route]}>
          <AuthProvider>
            <NotifierProvider>
              <Routes>
                <Route path={path} element={ui} />
                <Route path="/login" element={<div>Giriş sayfası</div>} />
              </Routes>
            </NotifierProvider>
          </AuthProvider>
        </MemoryRouter>
      </QueryClientProvider>
    </ThemeProvider>,
  )
}
