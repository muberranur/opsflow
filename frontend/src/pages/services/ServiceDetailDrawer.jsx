import { Link as RouterLink } from 'react-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Divider from '@mui/material/Divider'
import Drawer from '@mui/material/Drawer'
import IconButton from '@mui/material/IconButton'
import Stack from '@mui/material/Stack'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableHead from '@mui/material/TableHead'
import TableRow from '@mui/material/TableRow'
import Typography from '@mui/material/Typography'
import { useColorScheme } from '@mui/material/styles'
import { LineChart } from '@mui/x-charts/LineChart'
import CloseRounded from '@mui/icons-material/CloseRounded'
import EditRounded from '@mui/icons-material/EditRounded'
import RefreshRounded from '@mui/icons-material/RefreshRounded'
import { api } from '../../api/client'
import { serviceHealthQuery } from '../../api/queries'
import { useAuth } from '../../auth/AuthContext'
import Meter from '../../components/Meter'
import { useNotify } from '../../components/Notifier'
import { Empty, ErrorState, Loading } from '../../components/QueryState'
import StatusChip from '../../components/StatusChip'
import { seriesColor } from '../../theme'
import { environment, healthStatus, labelOf } from '../../utils/labels'
import { formatDateTime, formatMs, formatPercent, formatRelative, formatTime, parseDate } from '../../utils/format'

function Field({ label, children }) {
  return (
    <div>
      <Typography variant="caption" sx={{ color: 'text.secondary' }}>
        {label}
      </Typography>
      <Typography component="div" sx={{ wordBreak: 'break-all' }}>
        {children || '-'}
      </Typography>
    </div>
  )
}

function ResponseTimeChart({ checks }) {
  const { mode, systemMode } = useColorScheme()
  const dark = (mode === 'system' ? systemMode : mode) === 'dark'
  // Grafik eski -> yeni sırada; yanıt vermeyen kontroller boşluk olarak görünür
  const points = [...checks].reverse()

  return (
    <LineChart
      height={200}
      hideLegend
      skipAnimation
      margin={{ left: 8, right: 16, top: 16, bottom: 8 }}
      xAxis={[
        {
          scaleType: 'time',
          data: points.map((c) => parseDate(c.checkedAt)),
          valueFormatter: (value) => formatTime(value),
        },
      ]}
      yAxis={[{ width: 56, valueFormatter: (value) => `${value} ms`, min: 0 }]}
      series={[
        {
          data: points.map((c) => (c.status === 'DOWN' ? null : c.responseTimeMs)),
          label: 'Yanıt süresi',
          color: dark ? seriesColor.dark : seriesColor.light,
          showMark: false,
          valueFormatter: (value) => (value === null ? 'yanıt yok' : formatMs(value)),
        },
      ]}
      grid={{ horizontal: true }}
    />
  )
}

export default function ServiceDetailDrawer({ service, onClose, onEdit }) {
  const { canOperate, isAdmin } = useAuth()
  const queryClient = useQueryClient()
  const notify = useNotify()
  const health = useQuery(serviceHealthQuery(service?.id))

  const checkNow = useMutation({
    mutationFn: () => api.post(`/services/${service.id}/health-check`),
    onSuccess: (result) => {
      queryClient.invalidateQueries({ queryKey: ['services'] })
      queryClient.invalidateQueries({ queryKey: ['alerts'] })
      queryClient.invalidateQueries({ queryKey: ['dashboard'] })
      notify(`Kontrol tamamlandı: ${labelOf(healthStatus, result.status)}`, result.status === 'DOWN' ? 'warning' : 'success')
    },
    onError: (error) => notify(error.message, 'error'),
  })

  const availability = health.data?.availability24h

  return (
    <Drawer anchor="right" open={Boolean(service)} onClose={onClose} slotProps={{ paper: { sx: { width: { xs: '100%', sm: 560 } } } }}>
      {service && (
        <Box sx={{ p: 3 }}>
          <Stack direction="row" sx={{ alignItems: 'flex-start', justifyContent: 'space-between', mb: 2 }}>
            <div>
              <Typography variant="h5" component="h2">
                {service.name}
              </Typography>
              <Stack direction="row" spacing={1} sx={{ mt: 1, alignItems: 'center' }}>
                <StatusChip map={healthStatus} value={service.enabled ? service.healthStatus : 'UNKNOWN'} />
                <Typography variant="body2" sx={{ color: 'text.secondary' }}>
                  {labelOf(environment, service.environment)}
                  {!service.enabled && ' · pasif'}
                </Typography>
              </Stack>
            </div>
            <IconButton onClick={onClose} aria-label="Kapat">
              <CloseRounded />
            </IconButton>
          </Stack>

          <Stack direction="row" spacing={1} sx={{ mb: 3, flexWrap: 'wrap' }}>
            {canOperate && service.enabled && (
              <Button variant="contained" startIcon={<RefreshRounded />} onClick={() => checkNow.mutate()} disabled={checkNow.isPending}>
                {checkNow.isPending ? 'Kontrol ediliyor...' : 'Şimdi kontrol et'}
              </Button>
            )}
            {isAdmin && (
              <Button variant="outlined" startIcon={<EditRounded />} onClick={() => onEdit(service)}>
                Düzenle
              </Button>
            )}
            <Button component={RouterLink} to={`/alerts?serviceId=${service.id}`}>
              Alarmlar
            </Button>
          </Stack>

          <Stack spacing={2} sx={{ mb: 3 }}>
            <Field label="Health URL">
              <code>{service.healthUrl}</code>
            </Field>
            <Stack direction="row" spacing={4}>
              <Field label="Sorumlu ekip">{service.ownerTeam}</Field>
              <Field label="Son kontrol">{service.lastCheckedAt ? formatRelative(service.lastCheckedAt) : 'henüz yok'}</Field>
              <Field label="Ardışık hata">{String(service.consecutiveFailures)}</Field>
            </Stack>
            {service.lastError && <Field label="Son hata">{service.lastError}</Field>}
            {service.description && <Field label="Açıklama">{service.description}</Field>}
          </Stack>

          <Divider sx={{ mb: 2 }} />

          {health.isPending ? (
            <Loading />
          ) : health.error ? (
            <ErrorState error={health.error} onRetry={health.refetch} />
          ) : (
            <>
              <Typography variant="h6" component="h3" sx={{ mb: 1 }}>
                Son 24 saat
              </Typography>
              <Stack direction="row" spacing={2} sx={{ alignItems: 'center', mb: 1 }}>
                <Typography sx={{ fontSize: '1.6rem', fontWeight: 600 }}>{formatPercent(availability)}</Typography>
                <Typography variant="body2" sx={{ color: 'text.secondary' }}>
                  erişilebilirlik · {health.data.checks24h} kontrol
                </Typography>
              </Stack>
              <Meter
                value={availability}
                tone={availability === null ? 'neutral' : availability >= 99 ? 'good' : availability >= 95 ? 'warning' : 'critical'}
                label={`Erişilebilirlik ${formatPercent(availability)}`}
              />

              <Typography variant="h6" component="h3" sx={{ mt: 3 }}>
                Yanıt süresi
              </Typography>
              {health.data.recentChecks.length === 0 ? (
                <Empty>Henüz kontrol yapılmadı.</Empty>
              ) : (
                <>
                  <ResponseTimeChart checks={health.data.recentChecks} />
                  <Typography variant="h6" component="h3" sx={{ mt: 2, mb: 1 }}>
                    Son kontroller
                  </Typography>
                  <Table size="small" aria-label="Son sağlık kontrolleri">
                    <TableHead>
                      <TableRow>
                        <TableCell>Zaman</TableCell>
                        <TableCell>Durum</TableCell>
                        <TableCell align="right">HTTP</TableCell>
                        <TableCell align="right">Süre</TableCell>
                      </TableRow>
                    </TableHead>
                    <TableBody>
                      {health.data.recentChecks.slice(0, 15).map((check) => (
                        <TableRow key={check.checkedAt}>
                          <TableCell title={formatDateTime(check.checkedAt)}>{formatTime(check.checkedAt)}</TableCell>
                          <TableCell>
                            <StatusChip map={healthStatus} value={check.status} />
                            {check.error && (
                              <Typography variant="caption" component="div" sx={{ color: 'text.secondary' }}>
                                {check.error}
                              </Typography>
                            )}
                          </TableCell>
                          <TableCell align="right">{check.httpStatus ?? '-'}</TableCell>
                          <TableCell align="right">{formatMs(check.responseTimeMs)}</TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </>
              )}
            </>
          )}
        </Box>
      )}
    </Drawer>
  )
}
