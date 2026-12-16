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
    expect(calls.find((call) => call.path === '/api/auth/login').body).toEqual({
      email: 'op@test.local',
      password: 'password123',
    })
  })

  it('demo modu kapalıyken demo düğmesini göstermez', async () => {
    const calls = mockApi({ 'GET /api/health': { status: 'UP', demo: false } })
    renderApp(<LoginPage />, { route: '/login', path: '/login' })

    await waitFor(() => expect(calls.some((call) => call.path === '/api/health')).toBe(true))
    expect(screen.queryByRole('button', { name: /Demo hesabıyla gir/ })).not.toBeInTheDocument()
  })

  it('demo modunda tek tıkla giriş yapar', async () => {
    mockApi({
      'GET /api/health': { status: 'UP', demo: true },
      'POST /api/auth/demo': { accessToken: 'jwt', tokenType: 'Bearer', expiresIn: 3600, user: users.operator },
    })
    renderApp(<LoginPage />, { route: '/login', path: '/login' })

    await userEvent.click(await screen.findByRole('button', { name: /Demo hesabıyla gir/ }))

    await waitFor(() => expect(JSON.parse(localStorage.getItem('opsflow.session')).accessToken).toBe('jwt'))
  })
})
