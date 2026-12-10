import { api } from './client'

/**
 * TanStack Query sorgu tanımları. Anahtarlar hiyerarşiktir: bir işlemden sonra
 * ['alerts'] geçersiz kılınınca tüm alarm listeleri yeniden yüklenir.
 */

const LIVE = 30_000

export const dashboardQuery = () => ({
  queryKey: ['dashboard'],
  queryFn: () => api.get('/dashboard/summary'),
  refetchInterval: LIVE,
})

export const servicesQuery = (filters = {}) => ({
  queryKey: ['services', filters],
  queryFn: () => api.get('/services', filters),
  refetchInterval: LIVE,
})

export const serviceHealthQuery = (id, limit = 50) => ({
  queryKey: ['services', id, 'health', limit],
  queryFn: () => api.get(`/services/${id}/health`, { limit }),
  refetchInterval: LIVE,
  enabled: Boolean(id),
})

export const alertsQuery = (filters = {}) => ({
  queryKey: ['alerts', filters],
  queryFn: () => api.get('/alerts', filters),
  refetchInterval: LIVE,
})

export const incidentsQuery = (filters = {}) => ({
  queryKey: ['incidents', filters],
  queryFn: () => api.get('/incidents', filters),
})

export const incidentQuery = (id) => ({
  queryKey: ['incidents', id],
  queryFn: () => api.get(`/incidents/${id}`),
})

export const incidentTimelineQuery = (id) => ({
  queryKey: ['incidents', id, 'updates'],
  queryFn: () => api.get(`/incidents/${id}/updates`),
})

export const postMortemQuery = (id) => ({
  queryKey: ['incidents', id, 'postmortem'],
  queryFn: () => api.get(`/incidents/${id}/postmortem`).catch((error) => {
    // Henüz yazılmamış post-mortem hata değildir
    if (error.status === 404) {
      return null
    }
    throw error
  }),
})

export const sloQuery = (filters = {}) => ({
  queryKey: ['slo', filters],
  queryFn: () => api.get('/slo', filters),
  refetchInterval: LIVE,
})

export const backupSummaryQuery = () => ({
  queryKey: ['backups', 'summary'],
  queryFn: () => api.get('/backups/summary'),
  refetchInterval: LIVE,
})

export const backupsQuery = (filters = {}) => ({
  queryKey: ['backups', 'list', filters],
  queryFn: () => api.get('/backups', filters),
})

// Kullanıcı listesi Admin/Operator içindir; Viewer'da sorgu çalıştırılmaz
export const usersQuery = (enabled = true) => ({
  queryKey: ['users'],
  queryFn: () => api.get('/users'),
  enabled,
  staleTime: 60_000,
})

export const auditQuery = (filters = {}) => ({
  queryKey: ['audit', filters],
  queryFn: () => api.get('/audit-events', filters),
})
