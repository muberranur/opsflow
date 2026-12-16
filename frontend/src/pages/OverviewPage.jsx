import { Link as RouterLink } from 'react-router'
import { useQuery } from '@tanstack/react-query'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import CardHeader from '@mui/material/CardHeader'
import Grid from '@mui/material/Grid'
import Link from '@mui/material/Link'
import List from '@mui/material/List'
import ListItem from '@mui/material/ListItem'
import ListItemText from '@mui/material/ListItemText'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import OpenInNewRounded from '@mui/icons-material/OpenInNewRounded'
import PageHeader from '../components/PageHeader'
import StatTile from '../components/StatTile'
import StatusChip from '../components/StatusChip'
import { Empty, ErrorState, Loading } from '../components/QueryState'
import { GRAFANA_ENABLED, grafanaDashboardUrl } from '../utils/grafana'
import { dashboardQuery } from '../api/queries'
import { alertSeverity, alertSource, backupStatus, healthStatus, incidentPriority, labelOf, sloState } from '../utils/labels'
import { formatDateTime, formatRelative } from '../utils/format'

function sumOf(map) {
  return Object.values(map || {}).reduce((total, n) => total + n, 0)
}

// Bölüm hesaplanamadıysa (backend errors listesi) yalnızca o kart uyarı gösterir
function SectionError({ name }) {
  return <Alert severity="warning">Bu bölüm şu an hesaplanamadı ({name}). Diğer bölümler güncel.</Alert>
}

function BreakdownList({ map, labels, order }) {
  return (
    <Stack spacing={1}>
      {order.map((key) => (
        <Stack key={key} direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center' }}>
          <StatusChip map={labels} value={key} />
          <Typography sx={{ fontWeight: 600, fontVariantNumeric: 'tabular-nums' }}>{map?.[key] ?? 0}</Typography>
        </Stack>
      ))}
    </Stack>
  )
}

export default function OverviewPage() {
  const { data, isPending, error, refetch, dataUpdatedAt } = useQuery(dashboardQuery())

  if (isPending) {
    return <Loading />
  }
  if (error) {
    return <ErrorState error={error} onRetry={refetch} />
  }

  const { services, alerts, incidents, slo, backups, errors = [] } = data
  const down = services?.byStatus?.DOWN ?? 0
  const degraded = services?.byStatus?.DEGRADED ?? 0
  const critical = alerts?.activeBySeverity?.CRITICAL ?? 0
  const breached = slo?.BREACHED ?? 0
  const failedBackups = (backups || []).filter((b) => b.lastRun?.status === 'FAILED').length
  const staleBackups = (backups || []).filter((b) => b.hoursSinceLastSuccess === null || b.hoursSinceLastSuccess > 26).length

  return (
    <>
      <PageHeader
        title="Genel Bakış"
        subtitle={`Son güncelleme: ${formatRelative(dataUpdatedAt)} · her 30 saniyede yenilenir`}
        actions={
          GRAFANA_ENABLED && (
            <Button
              variant="outlined"
              endIcon={<OpenInNewRounded />}
              href={grafanaDashboardUrl()}
              target="_blank"
              rel="noreferrer"
            >
              Grafana panosu
            </Button>
          )
        }
      />

      {errors.length > 0 && (
        <Alert severity="warning" sx={{ mb: 2 }}>
          Bazı bölümler hesaplanamadı: {errors.join(', ')}. Diğer bilgiler güncel.
        </Alert>
      )}

      <Grid container spacing={2} sx={{ mb: 3 }}>
        <Grid size={{ xs: 12, sm: 6, lg: 3 }}>
          <StatTile
            label="Erişilemeyen servis"
            value={services ? down : '-'}
            hint={services ? `${services.enabled} aktif servisten · ${degraded} yavaş` : 'Hesaplanamadı'}
            tone={down > 0 ? 'critical' : degraded > 0 ? 'warning' : 'good'}
            to="/services"
          />
        </Grid>
        <Grid size={{ xs: 12, sm: 6, lg: 3 }}>
          <StatTile
            label="Aktif alarm"
            value={alerts ? alerts.active : '-'}
            hint={alerts ? `${critical} kritik` : 'Hesaplanamadı'}
            tone={critical > 0 ? 'critical' : alerts?.active > 0 ? 'warning' : 'good'}
            to="/alerts"
          />
        </Grid>
        <Grid size={{ xs: 12, sm: 6, lg: 3 }}>
          <StatTile
            label="Açık incident"
            value={incidents ? incidents.open : '-'}
            hint={incidents ? `${incidents.openByPriority?.CRITICAL ?? 0} kritik öncelikli` : 'Hesaplanamadı'}
            tone={incidents?.openByPriority?.CRITICAL > 0 ? 'critical' : incidents?.open > 0 ? 'warning' : 'good'}
            to="/incidents"
          />
        </Grid>
        <Grid size={{ xs: 12, sm: 6, lg: 3 }}>
          <StatTile
            label="Hedefi aşılan SLO"
            value={slo ? breached : '-'}
            hint={slo ? `${sumOf(slo)} SLO tanımlı · ${slo.AT_RISK ?? 0} risk altında` : 'Hesaplanamadı'}
            tone={breached > 0 ? 'critical' : slo?.AT_RISK > 0 ? 'warning' : 'good'}
            to="/reliability"
          />
        </Grid>
      </Grid>

      <Grid container spacing={2}>
        <Grid size={{ xs: 12, lg: 8 }}>
          <Card sx={{ height: '100%' }}>
            <CardHeader
              title="Son aktif alarmlar"
              action={
                <Button component={RouterLink} to="/alerts" size="small">
                  Tümü
                </Button>
              }
            />
            <CardContent sx={{ pt: 0 }}>
              {errors.includes('alerts') ? (
                <SectionError name="alarmlar" />
              ) : alerts.recentActive.length === 0 ? (
                <Empty>Aktif alarm yok.</Empty>
              ) : (
                <List disablePadding>
                  {alerts.recentActive.map((alert) => (
                    <ListItem key={alert.id} divider disableGutters sx={{ gap: 2 }}>
                      <StatusChip map={alertSeverity} value={alert.severity} />
                      <ListItemText
                        primary={
                          <Link component={RouterLink} to={`/alerts?focus=${alert.id}`} underline="hover" color="inherit">
                            {alert.title}
                          </Link>
                        }
                        secondary={`${labelOf(alertSource, alert.source)} · ${formatRelative(alert.startedAt)}`}
                      />
                      {alert.incidentId && (
                        <Link component={RouterLink} to={`/incidents/${alert.incidentId}`} variant="body2" sx={{ whiteSpace: 'nowrap' }}>
                          Incident #{alert.incidentId}
                        </Link>
                      )}
                    </ListItem>
                  ))}
                </List>
              )}
            </CardContent>
          </Card>
        </Grid>

        <Grid size={{ xs: 12, sm: 6, lg: 4 }}>
          <Card sx={{ height: '100%' }}>
            <CardHeader title="Servis sağlığı" subheader={services ? `${services.disabled} servis pasif` : undefined} />
            <CardContent sx={{ pt: 0 }}>
              {services ? (
                <BreakdownList map={services.byStatus} labels={healthStatus} order={['HEALTHY', 'DEGRADED', 'DOWN', 'UNKNOWN']} />
              ) : (
                <SectionError name="servisler" />
              )}
            </CardContent>
          </Card>
        </Grid>

        <Grid size={{ xs: 12, sm: 6, lg: 4 }}>
          <Card sx={{ height: '100%' }}>
            <CardHeader title="Açık incident'lar" subheader="Önceliğe göre" />
            <CardContent sx={{ pt: 0 }}>
              {incidents ? (
                <BreakdownList map={incidents.openByPriority} labels={incidentPriority} order={['CRITICAL', 'HIGH', 'MEDIUM', 'LOW']} />
              ) : (
                <SectionError name="incident'lar" />
              )}
            </CardContent>
          </Card>
        </Grid>

        <Grid size={{ xs: 12, sm: 6, lg: 4 }}>
          <Card sx={{ height: '100%' }}>
            <CardHeader title="SLO durumu" subheader="Örnek hedefler · SLA taahhüdü değildir" />
            <CardContent sx={{ pt: 0 }}>
              {slo ? (
                sumOf(slo) === 0 ? (
                  <Empty>Henüz SLO tanımlanmamış.</Empty>
                ) : (
                  <BreakdownList map={slo} labels={sloState} order={['MET', 'AT_RISK', 'BREACHED', 'NO_DATA']} />
                )
              ) : (
                <SectionError name="SLO" />
              )}
            </CardContent>
          </Card>
        </Grid>

        <Grid size={{ xs: 12, sm: 6, lg: 4 }}>
          <Card sx={{ height: '100%' }}>
            <CardHeader
              title="Yedekleme"
              subheader={
                backups ? (failedBackups || staleBackups ? `${failedBackups} başarısız · ${staleBackups} gecikmiş` : 'RPO hedefi: 24 saat') : undefined
              }
            />
            <CardContent sx={{ pt: 0 }}>
              {!backups ? (
                <SectionError name="yedekler" />
              ) : backups.length === 0 ? (
                <Empty>Henüz yedek kaydı yok.</Empty>
              ) : (
                <Stack spacing={1.5}>
                  {backups.map((backup) => (
                    <div key={backup.target}>
                      <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center' }}>
                        <Typography sx={{ fontWeight: 600 }}>{backup.target}</Typography>
                        <StatusChip map={backupStatus} value={backup.lastRun?.status} />
                      </Stack>
                      <Typography variant="body2" sx={{ color: 'text.secondary' }}>
                        Son başarılı: {backup.lastSuccess ? formatDateTime(backup.lastSuccess.finishedAt ?? backup.lastSuccess.startedAt) : 'yok'}
                        {backup.lastRestoreTest && ` · geri yükleme testi ${formatRelative(backup.lastRestoreTest.restoreTestedAt)}`}
                      </Typography>
                    </div>
                  ))}
                </Stack>
              )}
            </CardContent>
          </Card>
        </Grid>
      </Grid>
    </>
  )
}
