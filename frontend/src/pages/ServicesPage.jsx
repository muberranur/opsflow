import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import Button from '@mui/material/Button'
import Paper from '@mui/material/Paper'
import Stack from '@mui/material/Stack'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableContainer from '@mui/material/TableContainer'
import TableHead from '@mui/material/TableHead'
import TableRow from '@mui/material/TableRow'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import AddRounded from '@mui/icons-material/AddRounded'
import { servicesQuery } from '../api/queries'
import { useAuth } from '../auth/AuthContext'
import PageHeader from '../components/PageHeader'
import { Empty, ErrorState, Loading } from '../components/QueryState'
import SelectFilter from '../components/SelectFilter'
import StatusChip from '../components/StatusChip'
import { useDebounced } from '../utils/useDebounced'
import { environment, healthStatus, labelOf, options } from '../utils/labels'
import { formatMs, formatRelative } from '../utils/format'
import ServiceDetailDrawer from './services/ServiceDetailDrawer'
import ServiceFormDialog from './services/ServiceFormDialog'

export default function ServicesPage() {
  const { isAdmin } = useAuth()
  const [filters, setFilters] = useState({ enabled: 'true' })
  const [search, setSearch] = useState('')
  const q = useDebounced(search.trim())
  const [selectedId, setSelectedId] = useState(null)
  const [form, setForm] = useState(null) // { service } düzenleme, {} ekleme

  const { data, isPending, error, refetch } = useQuery(servicesQuery({ ...filters, q }))
  const selected = data?.find((s) => s.id === selectedId) ?? null

  const setFilter = (key) => (value) => setFilters((current) => ({ ...current, [key]: value }))

  return (
    <>
      <PageHeader
        title="Servisler"
        subtitle="İzlenen servis envanteri ve sağlık durumu (FR-03, FR-04)"
        actions={
          isAdmin && (
            <Button variant="contained" startIcon={<AddRounded />} onClick={() => setForm({})}>
              Servis ekle
            </Button>
          )
        }
      />

      <Stack direction={{ xs: 'column', md: 'row' }} spacing={1.5} sx={{ mb: 2 }}>
        <TextField size="small" label="Ara" placeholder="Servis adı" value={search} onChange={(e) => setSearch(e.target.value)} />
        <SelectFilter label="Ortam" value={filters.environment} onChange={setFilter('environment')} options={options(environment)} />
        <SelectFilter label="Durum" value={filters.status} onChange={setFilter('status')} options={options(healthStatus)} />
        <SelectFilter
          label="Aktiflik"
          value={filters.enabled}
          onChange={setFilter('enabled')}
          options={[
            { value: 'true', label: 'Aktif' },
            { value: 'false', label: 'Pasif' },
          ]}
        />
      </Stack>

      {error ? (
        <ErrorState error={error} onRetry={refetch} />
      ) : (
        <TableContainer component={Paper} variant="outlined">
          <Table aria-label="Servisler">
            <TableHead>
              <TableRow>
                <TableCell>Servis</TableCell>
                <TableCell>Ortam</TableCell>
                <TableCell>Durum</TableCell>
                <TableCell align="right">Yanıt süresi</TableCell>
                <TableCell>Son kontrol</TableCell>
                <TableCell>Ekip</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {isPending ? (
                <TableRow>
                  <TableCell colSpan={6}>
                    <Loading />
                  </TableCell>
                </TableRow>
              ) : data.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={6}>
                    <Empty>{isAdmin ? 'Kayıt yok. "Servis ekle" ile ilk servisi tanımlayın.' : 'Kayıt yok.'}</Empty>
                  </TableCell>
                </TableRow>
              ) : (
                data.map((service) => (
                  <TableRow
                    key={service.id}
                    hover
                    selected={service.id === selectedId}
                    onClick={() => setSelectedId(service.id)}
                    sx={{ cursor: 'pointer' }}
                  >
                    <TableCell>
                      <Typography sx={{ fontWeight: 600 }}>{service.name}</Typography>
                      {service.lastError && service.healthStatus === 'DOWN' && (
                        <Typography variant="caption" sx={{ color: 'text.secondary' }}>
                          {service.lastError}
                        </Typography>
                      )}
                    </TableCell>
                    <TableCell>{labelOf(environment, service.environment)}</TableCell>
                    <TableCell>
                      <StatusChip map={healthStatus} value={service.enabled ? service.healthStatus : 'UNKNOWN'} />
                    </TableCell>
                    <TableCell align="right">{formatMs(service.lastResponseTimeMs)}</TableCell>
                    <TableCell>{service.lastCheckedAt ? formatRelative(service.lastCheckedAt) : '-'}</TableCell>
                    <TableCell>{service.ownerTeam || '-'}</TableCell>
                  </TableRow>
                ))
              )}
            </TableBody>
          </Table>
        </TableContainer>
      )}

      <ServiceDetailDrawer
        service={selected}
        onClose={() => setSelectedId(null)}
        onEdit={(service) => setForm({ service })}
      />
      {form && (
        <ServiceFormDialog
          open
          service={form.service}
          onClose={(saved) => {
            setForm(null)
            if (saved && !form.service) {
              setSelectedId(saved.id)
            }
          }}
        />
      )}
    </>
  )
}
