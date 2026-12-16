import { describe, expect, it } from 'vitest'
import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { mockApi, renderApp, signIn, users } from '../test/render'
import AlertsPage from './AlertsPage'

const alert = {
  id: 7,
  source: 'HEALTH_CHECK',
  severity: 'CRITICAL',
  status: 'OPEN',
  title: 'payment-api servisi erişilemiyor',
  message: '2 ardışık sağlık kontrolü başarısız.',
  serviceId: 2,
  incidentId: null,
  startedAt: '2026-12-10T10:00:00',
}
const page = (content) => ({ content, page: 0, size: 20, totalElements: content.length, totalPages: 1 })

function routes(overrides = {}) {
  return {
    'GET /api/alerts': page([alert]),
    'GET /api/services': [{ id: 2, name: 'payment-api' }],
    'GET /api/users': [users.operator],
    ...overrides,
  }
}

describe('AlertsPage', () => {
  it('Viewer alarmları görür ama işlem düğmesi görmez', async () => {
    signIn(users.viewer)
    mockApi(routes())
    renderApp(<AlertsPage />)

    const row = (await screen.findByText(alert.title)).closest('tr')
    expect(within(row).getByText('payment-api')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Onayla' })).not.toBeInTheDocument()
    expect(screen.queryByRole('columnheader', { name: 'İşlemler' })).not.toBeInTheDocument()
  })

  it('Operator alarmı onaylar', async () => {
    signIn(users.operator)
    const calls = mockApi(routes({ 'PATCH /api/alerts/7': { ...alert, status: 'ACKNOWLEDGED' } }))
    renderApp(<AlertsPage />)

    await userEvent.click(await screen.findByRole('button', { name: 'Onayla' }))

    await waitFor(() => expect(calls.find((c) => c.method === 'PATCH')).toBeDefined())
    expect(calls.find((c) => c.method === 'PATCH')).toMatchObject({ path: '/api/alerts/7', body: { status: 'ACKNOWLEDGED' } })
    expect(await screen.findByText('Alarm onaylandı.')).toBeInTheDocument()
  })

  it('varsayılan olarak yalnızca aktif alarmları ister', async () => {
    signIn(users.viewer)
    const calls = mockApi(routes())
    renderApp(<AlertsPage />)

    await screen.findByText(alert.title)
    const request = calls.find((c) => c.path === '/api/alerts')
    expect(new URLSearchParams(request.query).get('active')).toBe('true')
  })
})
