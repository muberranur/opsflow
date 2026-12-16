// Grafana adresi derleme anında verilir. Geliştirmede varsayılan localhost:3000'dir;
// canlı demoda (Grafana yok) boş bırakılır ve Metrikler / Loglar ekranları açıklama gösterir.
export const GRAFANA_URL = (import.meta.env.VITE_GRAFANA_URL ?? (import.meta.env.DEV ? 'http://localhost:3000' : '')).replace(
  /\/+$/,
  '',
)
export const GRAFANA_ENABLED = Boolean(GRAFANA_URL)
export const DASHBOARD_UID = 'opsflow-overview'

// Grafana panosunda ilgili sayfanın bağlantısı (yeni sekmede açmak için)
export function grafanaDashboardUrl({ from = 'now-1h', vars = {} } = {}) {
  const params = new URLSearchParams({ from, to: 'now' })
  Object.entries(vars).forEach(([key, value]) => params.set(`var-${key}`, value))
  return `${GRAFANA_URL}/d/${DASHBOARD_UID}?${params}`
}
