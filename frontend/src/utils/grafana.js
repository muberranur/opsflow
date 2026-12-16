export const GRAFANA_URL = import.meta.env.VITE_GRAFANA_URL || 'http://localhost:3000'
export const DASHBOARD_UID = 'opsflow-overview'

// Grafana panosunda ilgili sayfanın bağlantısı (yeni sekmede açmak için)
export function grafanaDashboardUrl({ from = 'now-1h', vars = {} } = {}) {
  const params = new URLSearchParams({ from, to: 'now' })
  Object.entries(vars).forEach(([key, value]) => params.set(`var-${key}`, value))
  return `${GRAFANA_URL}/d/${DASHBOARD_UID}?${params}`
}
