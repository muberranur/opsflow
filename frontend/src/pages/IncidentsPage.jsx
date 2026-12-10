import { useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { useQuery } from '@tanstack/react-query'
import Button from '@mui/material/Button'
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
import Typography from '@mui/material/Typography'
import AddRounded from '@mui/icons-material/AddRounded'
import { incidentsQuery, usersQuery } from '../api/queries'
import { useAuth } from '../auth/AuthContext'
import PageHeader from '../components/PageHeader'
import { Empty, ErrorState, Loading } from '../components/QueryState'
import SelectFilter from '../components/SelectFilter'
import StatusChip from '../components/StatusChip'
import { incidentPriority, incidentStatus, options } from '../utils/labels'
import { durationBetween, formatDateTime, formatRelative } from '../utils/format'
import { useDebounced } from '../utils/useDebounced'
import { useUserNames } from '../utils/useUsers'
import CreateIncidentDialog from './incidents/CreateIncidentDialog'

export default function IncidentsPage() {
  const { canOperate } = useAuth()
  const navigate = useNavigate()
  const userName = useUserNames()
  const [params, setParams] = useSearchParams()
  const [search, setSearch] = useState('')
  const q = useDebounced(search.trim())
  const [page, setPage] = useState(0)
  const [size, setSize] = useState(20)
  const [creating, setCreating] = useState(false)
  const users = useQuery(usersQuery(canOperate))

  const filters = {
    status: params.get('status') || undefined,
    priority: params.get('priority') || undefined,
    assigneeId: params.get('assigneeId') || undefined,
    q,
    page,
    size,
  }
  const setParam = (key) => (value) => {
    const next = new URLSearchParams(params)
    if (value) {
      next.set(key, value)
    } else {
      next.delete(key)
    }
    setParams(next, { replace: true })
    setPage(0)
  }

  const { data, isPending, error, refetch } = useQuery(incidentsQuery(filters))

  return (
    <>
      <PageHeader
        title="Incident'lar"
        subtitle="Müdahale gerektiren operasyonel olaylar (FR-10, FR-11)"
        actions={
          canOperate && (
            <Button variant="contained" startIcon={<AddRounded />} onClick={() => setCreating(true)}>
              Yeni incident
            </Button>
          )
        }
      />

      <Stack direction={{ xs: 'column', md: 'row' }} spacing={1.5} sx={{ mb: 2 }}>
        <TextField size="small" label="Ara" placeholder="Başlık" value={search} onChange={(e) => setSearch(e.target.value)} />
        <SelectFilter label="Durum" value={filters.status} onChange={setParam('status')} options={options(incidentStatus)} />
        <SelectFilter label="Öncelik" value={filters.priority} onChange={setParam('priority')} options={options(incidentPriority)} />
        {canOperate && (
          <SelectFilter
            label="Sorumlu"
            value={filters.assigneeId}
            onChange={setParam('assigneeId')}
            options={(users.data || []).map((u) => ({ value: String(u.id), label: u.name }))}
          />
        )}
      </Stack>

      {error ? (
        <ErrorState error={error} onRetry={refetch} />
      ) : (
        <Paper variant="outlined">
          <TableContainer>
            <Table aria-label="Incident'lar">
              <TableHead>
                <TableRow>
                  <TableCell>#</TableCell>
                  <TableCell>Başlık</TableCell>
                  <TableCell>Öncelik</TableCell>
                  <TableCell>Durum</TableCell>
                  <TableCell>Sorumlu</TableCell>
                  <TableCell>Başladı</TableCell>
                  <TableCell>Süre</TableCell>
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
                      <Empty>Kayıt yok.</Empty>
                    </TableCell>
                  </TableRow>
                ) : (
                  data.content.map((incident) => (
                    <TableRow
                      key={incident.id}
                      hover
                      onClick={() => navigate(`/incidents/${incident.id}`)}
                      sx={{ cursor: 'pointer' }}
                    >
                      <TableCell>{incident.id}</TableCell>
                      <TableCell>
                        <Typography sx={{ fontWeight: 600 }}>{incident.title}</Typography>
                      </TableCell>
                      <TableCell>
                        <StatusChip map={incidentPriority} value={incident.priority} />
                      </TableCell>
                      <TableCell>
                        <StatusChip map={incidentStatus} value={incident.status} />
                      </TableCell>
                      <TableCell>{userName(incident.assigneeId) ?? '-'}</TableCell>
                      <TableCell title={formatDateTime(incident.startedAt)}>{formatRelative(incident.startedAt)}</TableCell>
                      <TableCell>
                        {durationBetween(incident.startedAt, incident.resolvedAt ?? new Date())}
                        {!incident.resolvedAt && ' (sürüyor)'}
                      </TableCell>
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

      {creating && <CreateIncidentDialog onClose={() => setCreating(false)} />}
    </>
  )
}
