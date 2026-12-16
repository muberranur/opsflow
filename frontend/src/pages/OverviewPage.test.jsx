import { describe, expect, it } from 'vitest'
import { screen } from '@testing-library/react'
import { mockApi, renderApp, signIn, users } from '../test/render'
import OverviewPage from './OverviewPage'

const summary = {
  services: { enabled: 3, disabled: 1, byStatus: { HEALTHY: 1, DEGRADED: 1, DOWN: 1, UNKNOWN: 0 } },
  alerts: {
    active: 2,
    activeBySeverity: { INFO: 0, WARNING: 1, CRITICAL: 1 },
    recentActive: [
      { id: 7, source: 'HEALTH_CHECK', severity: 'CRITICAL', status: 'OPEN', title: 'payment-api servisi erişilemiyor', startedAt: '2026-12-10T10:00:00', incidentId: null },
    ],
  },
  incidents: { open: 1, openByPriority: { LOW: 0, MEDIUM: 0, HIGH: 1, CRITICAL: 0 } },
  slo: { MET: 2, BREACHED: 1 },
  backups: [],
  errors: [],
  generatedAt: '2026-12-10T10:05:00',
}

describe('OverviewPage', () => {
  it('durum kutucuklarını ve son alarmları gösterir', async () => {
    signIn(users.viewer)
    mockApi({ 'GET /api/dashboard/summary': summary })
    renderApp(<OverviewPage />)

    expect(await screen.findByText('payment-api servisi erişilemiyor')).toBeInTheDocument()
    expect(screen.getByText('3 aktif servisten · 1 yavaş')).toBeInTheDocument()
    expect(screen.getByText('1 kritik')).toBeInTheDocument()
    expect(screen.getByText('3 SLO tanımlı · 0 risk altında')).toBeInTheDocument()
  })

  it('bir bölüm hesaplanamazsa diğerleri yine görünür (NFR-03)', async () => {
    signIn(users.viewer)
    mockApi({ 'GET /api/dashboard/summary': { ...summary, slo: null, errors: ['slo'] } })
    renderApp(<OverviewPage />)

    expect(await screen.findByText(/Bazı bölümler hesaplanamadı: slo/)).toBeInTheDocument()
    expect(screen.getByText('payment-api servisi erişilemiyor')).toBeInTheDocument()
    expect(screen.getByText(/Bu bölüm şu an hesaplanamadı \(SLO\)/)).toBeInTheDocument()
  })

  it('backend erişilemezse anlaşılır hata ve tekrar dene düğmesi gösterir', async () => {
    signIn(users.viewer)
    global.fetch = () => Promise.reject(new TypeError('Failed to fetch'))
    renderApp(<OverviewPage />)

    expect(await screen.findByText(/Sunucuya ulaşılamıyor/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Tekrar dene' })).toBeInTheDocument()
  })
})
