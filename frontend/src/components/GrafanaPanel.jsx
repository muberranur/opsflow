import Box from '@mui/material/Box'
import Card from '@mui/material/Card'
import { useColorScheme } from '@mui/material/styles'
import { DASHBOARD_UID, GRAFANA_URL } from '../utils/grafana'

/**
 * Grafana panosundaki tek bir paneli gömer (FR-06 / FR-07).
 * Metrik ve log verisi Prometheus/Loki'de kalır; OpsFlow yalnızca görüntüler.
 * Grafana'da embedding ve anonim Viewer erişimi açık olmalı (docker-compose.yml).
 */
export default function GrafanaPanel({ panelId, title, from = 'now-1h', vars = {}, height = 280 }) {
  const { mode, systemMode } = useColorScheme()
  const theme = (mode === 'system' ? systemMode : mode) === 'dark' ? 'dark' : 'light'

  const params = new URLSearchParams({ panelId, from, to: 'now', theme, refresh: '30s' })
  Object.entries(vars).forEach(([key, value]) => {
    ;[].concat(value).forEach((v) => params.append(`var-${key}`, v))
  })

  return (
    <Card sx={{ overflow: 'hidden' }}>
      <Box
        component="iframe"
        title={title}
        src={`${GRAFANA_URL}/d-solo/${DASHBOARD_UID}?${params}`}
        loading="lazy"
        sx={{ display: 'block', width: '100%', height, border: 0 }}
      />
    </Card>
  )
}
