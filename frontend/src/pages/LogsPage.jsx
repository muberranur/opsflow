import { useState } from 'react'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import OpenInNewRounded from '@mui/icons-material/OpenInNewRounded'
import GrafanaPanel from '../components/GrafanaPanel'
import GrafanaUnavailable from '../components/GrafanaUnavailable'
import { GRAFANA_ENABLED, GRAFANA_URL } from '../utils/grafana'
import PageHeader from '../components/PageHeader'
import SelectFilter from '../components/SelectFilter'
import TimeRangeSelect from '../components/TimeRangeSelect'
import { useDebounced } from '../utils/useDebounced'

// Alloy'un "service" etiketi: docker-compose servis adları
const services = ['backend', 'postgres', 'backup', 'prometheus', 'alertmanager', 'grafana', 'loki', 'alloy']
const levels = ['ERROR', 'WARN', 'INFO', 'DEBUG']

function exploreUrl({ service, level, search, from }) {
  const selector = [`service=~"${service || '.+'}"`]
  if (level) {
    selector.push(`level="${level}"`)
  }
  const expr = `{${selector.join(', ')}}${search ? ` |= \`${search}\`` : ''}`
  const panes = {
    logs: {
      datasource: 'loki',
      queries: [{ refId: 'A', expr, datasource: { type: 'loki', uid: 'loki' } }],
      range: { from, to: 'now' },
    },
  }
  return `${GRAFANA_URL}/explore?schemaVersion=1&panes=${encodeURIComponent(JSON.stringify(panes))}`
}

/**
 * FR-07: loglar Loki'de; servis / seviye / metin / zaman filtresiyle aranır.
 * Arama Grafana'nın log paneliyle yapılır; ayrıntılı sorgu için Explore.
 */
export default function LogsPage() {
  const [service, setService] = useState('backend')
  const [level, setLevel] = useState()
  const [search, setSearch] = useState('')
  const [from, setFrom] = useState('now-1h')
  const text = useDebounced(search.trim(), 500)

  const vars = { service: service || '$__all', level: level || '$__all', search: text }

  if (!GRAFANA_ENABLED) {
    return (
      <>
        <PageHeader title="Loglar" subtitle="Loki · servis, seviye, metin ve zaman filtresiyle arama (FR-07)" />
        <GrafanaUnavailable what="Log arama" />
      </>
    )
  }

  return (
    <>
      <PageHeader
        title="Loglar"
        subtitle="Loki · servis, seviye, metin ve zaman filtresiyle arama (FR-07)"
        actions={
          <Button
            variant="outlined"
            endIcon={<OpenInNewRounded />}
            href={exploreUrl({ service, level, search: text, from })}
            target="_blank"
            rel="noreferrer"
          >
            Grafana Explore
          </Button>
        }
      />

      <Stack direction={{ xs: 'column', lg: 'row' }} spacing={1.5} sx={{ mb: 2, alignItems: { lg: 'center' } }}>
        <SelectFilter label="Servis" value={service} onChange={setService} options={services.map((s) => ({ value: s, label: s }))} />
        <SelectFilter label="Seviye" value={level} onChange={setLevel} options={levels.map((l) => ({ value: l, label: l }))} />
        <TextField
          size="small"
          label="Metin ara"
          placeholder="Örn. exception, timeout"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          sx={{ minWidth: 240 }}
        />
        <TimeRangeSelect value={from} onChange={setFrom} />
      </Stack>

      {level && service !== 'backend' && (
        <Alert severity="info" sx={{ mb: 2 }}>
          Seviye etiketi yalnızca JSON log yazan servislerde (backend) bulunur.
        </Alert>
      )}

      <Stack spacing={2}>
        <GrafanaPanel panelId={24} title="Log seviyeleri" from={from} vars={vars} height={200} />
        <GrafanaPanel panelId={25} title="Loglar" from={from} vars={vars} height={560} />
      </Stack>
    </>
  )
}
