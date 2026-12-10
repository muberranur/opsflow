import { useState } from 'react'
import { Link as RouterLink, useSearchParams } from 'react-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Chip from '@mui/material/Chip'
import Link from '@mui/material/Link'
import Paper from '@mui/material/Paper'
import Stack from '@mui/material/Stack'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableContainer from '@mui/material/TableContainer'
import TableHead from '@mui/material/TableHead'
import TablePagination from '@mui/material/TablePagination'
import TableRow from '@mui/material/TableRow'
import TextField from '@mui/material/TextField'
import ToggleButton from '@mui/material/ToggleButton'
import ToggleButtonGroup from '@mui/material/ToggleButtonGroup'
import Typography from '@mui/material/Typography'
import { api } from '../api/client'
import { alertsQuery, servicesQuery } from '../api/queries'
import { useAuth } from '../auth/AuthContext'
import { useNotify } from '../components/Notifier'
import PageHeader from '../components/PageHeader'
import { Empty, ErrorState, Loading } from '../components/QueryState'
import SelectFilter from '../components/SelectFilter'
import StatusChip from '../components/StatusChip'
import { alertSeverity, alertSource, alertStatus, labelOf, options } from '../utils/labels'
import { durationBetween, formatDateTime, formatRelative } from '../utils/format'
import { useDebounced } from '../utils/useDebounced'
import { useUserNames } from '../utils/useUsers'
import CreateIncidentDialog from './alerts/CreateIncidentDialog'

export default function AlertsPage() {
  const { canOperate } = useAuth()
  const notify = useNotify()
  const queryClient = useQueryClient()
  const userName = useUserNames()
  const [params, setParams] = useSearchParams()
  const [search, setSearch] = useState('')
  const q = useDebounced(search.trim())
  const [page, setPage] = useState(0)
  const [size, setSize] = useState(20)
  const [incidentFor, setIncidentFor] = useState(null)

  // Filtreler URL'de tutulur: bağlantı paylaşılabilir, servis detayından gelinebilir
  const view = params.get('view') || 'active'
  const filters = {
    active: view === 'active' ? true : view === 'resolved' ? false : undefined,
    severity: params.get('severity') || undefined,
    source: params.get('source') || undefined,
    serviceId: params.get('serviceId') || undefined,
    q,
    page,
    size,
  }
  const focus = Number(params.get('focus')) || null

  const setParam = (key) => (value) => {
    const next = new URLSearchParams(params)
    if (value) {
      next.set(key, value)
    } else {
      next.delete(key)
    }
    next.delete('focus')
    setParams(next, { replace: true })
    setPage(0)
  }

  const { data, isPending, error, refetch } = useQuery(alertsQuery(filters))
  const services = useQuery(servicesQuery())
  const serviceName = (id) => services.data?.find((s) => s.id === id)?.name ?? (id ? `#${id}` : '-')

  const changeStatus = useMutation({
    mutationFn: ({ id, status }) => api.patch(`/alerts/${id}`, { status }),
    onSuccess: (alert) => {
      queryClient.invalidateQueries({ queryKey: ['alerts'] })
      queryClient.invalidateQueries({ queryKey: ['dashboard'] })
      notify(alert.status === 'RESOLVED' ? 'Alarm çözüldü.' : 'Alarm onaylandı.')
    },
    onError: (err) => notify(err.message, 'error'),
  })

  return (
    <>
      <PageHeader title="Alarmlar" subtitle="Sağlık kontrolleri ve Prometheus kurallarından gelen sinyaller (FR-08, FR-09)" />

      <Stack direction={{ xs: 'column', lg: 'row' }} spacing={1.5} sx={{ mb: 2, alignItems: { lg: 'center' } }}>
        <ToggleButtonGroup
          size="small"
          exclusive
          value={view}
          onChange={(_, value) => value && setParam('view')(value === 'active' ? undefined : value)}
          aria-label="Alarm durumu"
        >
          <ToggleButton value="active">Aktif</ToggleButton>
          <ToggleButton value="resolved">Çözülmüş</ToggleButton>
          <ToggleButton value="all">Tümü</ToggleButton>
        </ToggleButtonGroup>
        <TextField size="small" label="Ara" placeholder="Başlık" value={search} onChange={(e) => setSearch(e.target.value)} />
        <SelectFilter label="Önem" value={filters.severity} onChange={setParam('severity')} options={options(alertSeverity)} />
        <SelectFilter label="Kaynak" value={filters.source} onChange={setParam('source')} options={options(alertSource)} />
        <SelectFilter
          label="Servis"
          value={filters.serviceId}
          onChange={setParam('serviceId')}
          options={(services.data || []).map((s) => ({ value: String(s.id), label: s.name }))}
        />
      </Stack>

      {error ? (
        <ErrorState error={error} onRetry={refetch} />
      ) : (
        <Paper variant="outlined">
          <TableContainer>
            <Table aria-label="Alarmlar">
              <TableHead>
                <TableRow>
                  <TableCell>Önem</TableCell>
                  <TableCell>Alarm</TableCell>
                  <TableCell>Servis</TableCell>
                  <TableCell>Durum</TableCell>
                  <TableCell>Başladı</TableCell>
                  <TableCell>Incident</TableCell>
                  {canOperate && <TableCell align="right">İşlemler</TableCell>}
                </TableRow>
              </TableHead>
              <TableBody>
                {isPending ? (
                  <TableRow>
                    <TableCell colSpan={7}>
                      <Loading />
                    </TableCell>
                  </TableRow>
                ) : data.content.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={7}>
                      <Empty>{view === 'active' ? 'Aktif alarm yok. Her şey yolunda görünüyor.' : 'Kayıt yok.'}</Empty>
                    </TableCell>
                  </TableRow>
                ) : (
                  data.content.map((alert) => (
                    <TableRow key={alert.id} selected={alert.id === focus} hover>
                      <TableCell>
                        <StatusChip map={alertSeverity} value={alert.severity} />
                      </TableCell>
                      <TableCell sx={{ maxWidth: 420 }}>
                        <Typography sx={{ fontWeight: 600 }}>{alert.title}</Typography>
                        {alert.message && (
                          <Typography variant="body2" sx={{ color: 'text.secondary', whiteSpace: 'pre-line' }}>
                            {alert.message}
                          </Typography>
                        )}
                        <Chip size="small" variant="outlined" label={labelOf(alertSource, alert.source)} sx={{ mt: 0.5 }} />
                      </TableCell>
                      <TableCell>{alert.serviceId ? serviceName(alert.serviceId) : '-'}</TableCell>
                      <TableCell>
                        <StatusChip map={alertStatus} value={alert.status} />
                        <Typography variant="caption" component="div" sx={{ color: 'text.secondary', mt: 0.5 }}>
                          {alert.status === 'ACKNOWLEDGED' && `${userName(alert.acknowledgedBy) ?? ''} · ${formatRelative(alert.acknowledgedAt)}`}
                          {alert.status === 'RESOLVED' &&
                            `${alert.resolvedBy ? userName(alert.resolvedBy) : 'otomatik'} · ${durationBetween(alert.startedAt, alert.resolvedAt)} sürdü`}
                        </Typography>
                      </TableCell>
                      <TableCell title={formatDateTime(alert.startedAt)}>{formatRelative(alert.startedAt)}</TableCell>
                      <TableCell>
                        {alert.incidentId ? (
                          <Link component={RouterLink} to={`/incidents/${alert.incidentId}`}>
                            #{alert.incidentId}
                          </Link>
                        ) : (
                          '-'
                        )}
                      </TableCell>
                      {canOperate && (
                        <TableCell align="right">
                          <Box sx={{ display: 'inline-flex', gap: 1, '& .MuiButton-root': { whiteSpace: 'nowrap' } }}>
                            {alert.status === 'OPEN' && (
                              <Button
                                size="small"
                                variant="outlined"
                                disabled={changeStatus.isPending}
                                onClick={() => changeStatus.mutate({ id: alert.id, status: 'ACKNOWLEDGED' })}
                              >
                                Onayla
                              </Button>
                            )}
                            {alert.status !== 'RESOLVED' && (
                              <Button
                                size="small"
                                variant="outlined"
                                color="success"
                                disabled={changeStatus.isPending}
                                onClick={() => changeStatus.mutate({ id: alert.id, status: 'RESOLVED' })}
                              >
                                Çöz
                              </Button>
                            )}
                            {!alert.incidentId && (
                              <Button size="small" variant="contained" onClick={() => setIncidentFor(alert)}>
                                Incident aç
                              </Button>
                            )}
                          </Box>
                        </TableCell>
                      )}
                    </TableRow>
                  ))
                )}
              </TableBody>
            </Table>
          </TableContainer>
          {data && (
            <TablePagination
              component="div"
              count={data.totalElements}
              page={page}
              rowsPerPage={size}
              onPageChange={(_, next) => setPage(next)}
              onRowsPerPageChange={(event) => {
                setSize(Number(event.target.value))
                setPage(0)
              }}
              rowsPerPageOptions={[10, 20, 50]}
              labelRowsPerPage="Sayfa başına"
              labelDisplayedRows={({ from, to, count }) => `${from}-${to} / ${count}`}
            />
          )}
        </Paper>
      )}

      {incidentFor && <CreateIncidentDialog alert={incidentFor} onClose={() => setIncidentFor(null)} />}
    </>
  )
}
