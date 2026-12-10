import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import Stack from '@mui/material/Stack'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableContainer from '@mui/material/TableContainer'
import TableHead from '@mui/material/TableHead'
import TablePagination from '@mui/material/TablePagination'
import TableRow from '@mui/material/TableRow'
import TextField from '@mui/material/TextField'
import { auditQuery } from '../../api/queries'
import { Empty, ErrorState, Loading } from '../../components/QueryState'
import SelectFilter from '../../components/SelectFilter'
import { auditAction, labelOf, options } from '../../utils/labels'
import { formatDateTime, fromLocalInputValue } from '../../utils/format'

const entityTypes = ['INCIDENT', 'ALERT', 'SERVICE', 'USER', 'SLO', 'BACKUP'].map((v) => ({ value: v, label: v }))

// FR-13: kritik işlemler kim, ne zaman, ne yaptı
export default function AuditTab() {
  const [filters, setFilters] = useState({})
  const [page, setPage] = useState(0)
  const [size, setSize] = useState(20)
  const set = (key) => (value) => {
    setFilters((current) => ({ ...current, [key]: value || undefined }))
    setPage(0)
  }

  const { data, isPending, error, refetch } = useQuery(
    auditQuery({
      ...filters,
      from: fromLocalInputValue(filters.from),
      to: fromLocalInputValue(filters.to),
      page,
      size,
    }),
  )

  return (
    <>
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={1.5} sx={{ p: 2 }}>
        <SelectFilter label="İşlem" value={filters.action} onChange={set('action')} options={options(auditAction)} minWidth={220} />
        <SelectFilter label="Kayıt türü" value={filters.entityType} onChange={set('entityType')} options={entityTypes} />
        <TextField
          size="small"
          type="datetime-local"
          label="Başlangıç"
          value={filters.from ?? ''}
          onChange={(e) => set('from')(e.target.value)}
          slotProps={{ inputLabel: { shrink: true } }}
        />
        <TextField
          size="small"
          type="datetime-local"
          label="Bitiş"
          value={filters.to ?? ''}
          onChange={(e) => set('to')(e.target.value)}
          slotProps={{ inputLabel: { shrink: true } }}
        />
      </Stack>
      {error ? (
        <Stack sx={{ p: 2 }}>
          <ErrorState error={error} onRetry={refetch} />
        </Stack>
      ) : (
        <>
          <TableContainer>
            <Table size="small" aria-label="Audit kayıtları">
              <TableHead>
                <TableRow>
                  <TableCell>Zaman</TableCell>
                  <TableCell>Kullanıcı</TableCell>
                  <TableCell>İşlem</TableCell>
                  <TableCell>Kayıt</TableCell>
                  <TableCell>Ayrıntı</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {isPending ? (
                  <TableRow>
                    <TableCell colSpan={5}>
                      <Loading />
                    </TableCell>
                  </TableRow>
                ) : data.content.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={5}>
                      <Empty>Kayıt yok.</Empty>
                    </TableCell>
                  </TableRow>
                ) : (
                  data.content.map((event) => (
                    <TableRow key={event.id}>
                      <TableCell sx={{ whiteSpace: 'nowrap' }}>{formatDateTime(event.createdAt)}</TableCell>
                      <TableCell>{event.actorEmail || 'sistem'}</TableCell>
                      <TableCell>{labelOf(auditAction, event.action)}</TableCell>
                      <TableCell sx={{ whiteSpace: 'nowrap' }}>{event.entityType ? `${event.entityType} #${event.entityId}` : '-'}</TableCell>
                      <TableCell sx={{ wordBreak: 'break-word' }}>{event.details || '-'}</TableCell>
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
              rowsPerPageOptions={[20, 50, 100]}
              labelRowsPerPage="Sayfa başına"
              labelDisplayedRows={({ from, to, count }) => `${from}-${to} / ${count}`}
            />
          )}
        </>
      )}
    </>
  )
}
