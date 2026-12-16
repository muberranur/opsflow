import { describe, expect, it } from 'vitest'
import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { mockApi, renderApp, users } from '../test/render'
import LoginPage from './LoginPage'

describe('LoginPage', () => {
  it('hatalı şifrede kullanıcıya açık mesaj gösterir', async () => {
    mockApi({
      'POST /api/auth/login': () => new Response(JSON.stringify({ status: 401, message: 'Unauthorized' }), { status: 401 }),
    })
    renderApp(<LoginPage />, { route: '/login', path: '/login' })

    await userEvent.type(screen.getByLabelText(/E-posta/), 'admin@test.local')
    await userEvent.type(screen.getByLabelText(/Şifre/), 'yanlis-sifre')
    await userEvent.click(screen.getByRole('button', { name: 'Giriş yap' }))

    expect(await screen.findByText('E-posta veya şifre hatalı.')).toBeInTheDocument()
    expect(localStorage.getItem('opsflow.session')).toBeNull()
  })

  it('başarılı girişte oturumu saklar', async () => {
    const calls = mockApi({
      'POST /api/auth/login': { accessToken: 'jwt', tokenType: 'Bearer', expiresIn: 3600, user: users.operator },
    })
    renderApp(<LoginPage />, { route: '/login', path: '/login' })

    await userEvent.type(screen.getByLabelText(/E-posta/), ' op@test.local ')
    await userEvent.type(screen.getByLabelText(/Şifre/), 'password123')
    await userEvent.click(screen.getByRole('button', { name: 'Giriş yap' }))

    await waitFor(() => expect(JSON.parse(localStorage.getItem('opsflow.session')).user.role).toBe('OPERATOR'))
    expect(calls[0].body).toEqual({ email: 'op@test.local', password: 'password123' })
  })
})
