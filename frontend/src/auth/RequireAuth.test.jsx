import { describe, expect, it } from 'vitest'
import { render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { AuthProvider } from './AuthContext'
import { RequireAdmin, RequireAuth } from './RequireAuth'
import { signIn, users } from '../test/render'

function renderAt(route) {
  return render(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter initialEntries={[route]}>
        <AuthProvider>
          <Routes>
            <Route path="/login" element={<div>Giriş sayfası</div>} />
            <Route element={<RequireAuth />}>
              <Route path="/" element={<div>Genel Bakış</div>} />
              <Route element={<RequireAdmin />}>
                <Route path="/admin" element={<div>Yönetim</div>} />
              </Route>
            </Route>
          </Routes>
        </AuthProvider>
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

describe('RequireAuth', () => {
  it('giriş yapılmamışsa login sayfasına yönlendirir', () => {
    renderAt('/')
    expect(screen.getByText('Giriş sayfası')).toBeInTheDocument()
  })

  it('süresi dolmuş oturumu geçersiz sayar', () => {
    localStorage.setItem('opsflow.session', JSON.stringify({ accessToken: 'x', expiresAt: Date.now() - 1000, user: users.admin }))
    renderAt('/')
    expect(screen.getByText('Giriş sayfası')).toBeInTheDocument()
  })

  it('Yönetim sayfası yalnızca Admin içindir', () => {
    signIn(users.operator)
    renderAt('/admin')
    expect(screen.getByText('Genel Bakış')).toBeInTheDocument()
    expect(screen.queryByText('Yönetim')).not.toBeInTheDocument()
  })

  it('Admin yönetim sayfasını görür', () => {
    signIn(users.admin)
    renderAt('/admin')
    expect(screen.getByText('Yönetim')).toBeInTheDocument()
  })
})
