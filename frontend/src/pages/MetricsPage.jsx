import { useState } from 'react'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Grid from '@mui/material/Grid'
import Typography from '@mui/material/Typography'
import OpenInNewRounded from '@mui/icons-material/OpenInNewRounded'
import GrafanaPanel from '../components/GrafanaPanel'
import GrafanaUnavailable from '../components/GrafanaUnavailable'
import { GRAFANA_ENABLED, grafanaDashboardUrl } from '../utils/grafana'
import PageHeader from '../components/PageHeader'
import TimeRangeSelect from '../components/TimeRangeSelect'

// Grafana "OpsFlow - Genel Bakış" panosundaki panel ID'leri
const groups = [
  {
    title: 'İzlenen servisler',
    panels: [
      { id: 9, title: 'Servis durumu', size: 6 },
      { id: 10, title: 'Sağlık kontrolü yanıt süresi', size: 6 },
    ],
  },
  {
    title: 'OpsFlow API',
    panels: [
      { id: 12, title: 'İstek oranı', size: 4 },
      { id: 13, title: 'Gecikme p50 / p95 / p99', size: 4 },
      { id: 14, title: 'En yavaş uç noktalar', size: 4 },
      { id: 15, title: 'JVM heap', size: 4 },
      { id: 16, title: 'Process CPU', size: 4 },
      { id: 17, title: 'Veritabanı bağlantı havuzu', size: 4 },
    ],
  },
  {
    title: 'Sunucu',
    panels: [
      { id: 19, title: 'CPU kullanımı', size: 3 },
      { id: 20, title: 'Bellek kullanımı', size: 3 },
      { id: 21, title: 'Disk kullanımı', size: 3 },
      { id: 22, title: 'Ağ trafiği', size: 3 },
    ],
  },
]

/**
 * FR-06: metrikler Prometheus'ta kalır, Grafana panelleri gömülür.
 * OpsFlow metrik verisini kopyalamaz; burada yalnızca görüntülenir.
 */
export default function MetricsPage() {
  const [from, setFrom] = useState('now-1h')

  if (!GRAFANA_ENABLED) {
    return (
      <>
        <PageHeader title="Metrikler" subtitle="Prometheus metrikleri · Grafana panelleri (FR-05, FR-06)" />
        <GrafanaUnavailable what="Metrik panelleri" />
      </>
    )
  }

  return (
    <>
      <PageHeader
        title="Metrikler"
        subtitle="Prometheus metrikleri · Grafana panelleri (FR-05, FR-06)"
        actions={
          <>
            <TimeRangeSelect value={from} onChange={setFrom} />
            <Button variant="outlined" endIcon={<OpenInNewRounded />} href={grafanaDashboardUrl({ from })} target="_blank" rel="noreferrer">
              Grafana
            </Button>
          </>
        }
      />
      <Alert severity="info" sx={{ mb: 3 }}>
        Paneller boş görünüyorsa Grafana'nın çalıştığından emin olun (<code>docker compose up -d grafana</code>). Demo ortamı
        metrikleridir; gerçek üretim verisi değildir.
      </Alert>

      {groups.map((group) => (
        <section key={group.title}>
          <Typography variant="h6" component="h2" sx={{ mb: 1.5, mt: 1 }}>
            {group.title}
          </Typography>
          <Grid container spacing={2} sx={{ mb: 3 }}>
            {group.panels.map((panel) => (
              <Grid key={panel.id} size={{ xs: 12, md: panel.size === 3 ? 6 : panel.size, xl: panel.size }}>
                <GrafanaPanel panelId={panel.id} title={panel.title} from={from} />
              </Grid>
            ))}
          </Grid>
        </section>
      ))}
    </>
  )
}
