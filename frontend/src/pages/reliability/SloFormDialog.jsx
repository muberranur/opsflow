import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogTitle from '@mui/material/DialogTitle'
import InputAdornment from '@mui/material/InputAdornment'
import MenuItem from '@mui/material/MenuItem'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import { api } from '../../api/client'
import { servicesQuery } from '../../api/queries'
import { useNotify } from '../../components/Notifier'
import { options, sliType } from '../../utils/labels'

// SLO tanımı ekleme / düzenleme (yalnızca Admin)
export default function SloFormDialog({ slo, onClose }) {
  const editing = Boolean(slo)
  const queryClient = useQueryClient()
  const notify = useNotify()
  const services = useQuery(servicesQuery())
  const [form, setForm] = useState({
    serviceId: slo?.serviceId ?? '',
    name: slo?.name ?? '',
    sliType: slo?.sliType ?? 'AVAILABILITY',
    targetPercent: slo?.targetPercent ?? 99.5,
    windowDays: slo?.windowDays ?? 7,
    latencyThresholdMs: slo?.latencyThresholdMs ?? 500,
    description: slo?.description ?? '',
  })
  const set = (key) => (event) => setForm((current) => ({ ...current, [key]: event.target.value }))

  const mutation = useMutation({
    mutationFn: () => {
      const body = {
        name: form.name.trim(),
        sliType: form.sliType,
        targetPercent: Number(form.targetPercent),
        windowDays: Number(form.windowDays),
        latencyThresholdMs: form.sliType === 'LATENCY' ? Number(form.latencyThresholdMs) : null,
        description: form.description.trim() || null,
      }
      return editing ? api.patch(`/slo/${slo.id}`, body) : api.post('/slo', { ...body, serviceId: Number(form.serviceId) })
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['slo'] })
      queryClient.invalidateQueries({ queryKey: ['dashboard'] })
      notify(editing ? 'SLO güncellendi.' : 'SLO eklendi.')
      onClose()
    },
  })
  const fieldErrors = mutation.error?.fieldErrors || {}
  const budget = Math.max(0, 100 - Number(form.targetPercent || 0))

  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <form
        onSubmit={(event) => {
          event.preventDefault()
          mutation.mutate()
        }}
        noValidate
      >
        <DialogTitle>{editing ? "SLO'yu düzenle" : 'SLO tanımla'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {mutation.error && !Object.keys(fieldErrors).length && <Alert severity="error">{mutation.error.message}</Alert>}
            <TextField
              select
              label="Servis"
              value={form.serviceId}
              onChange={set('serviceId')}
              disabled={editing}
              required
              error={Boolean(fieldErrors.serviceId)}
              helperText={fieldErrors.serviceId || (editing ? 'Servis sonradan değiştirilemez.' : undefined)}
            >
              {(services.data || []).map((service) => (
                <MenuItem key={service.id} value={service.id}>
                  {service.name}
                </MenuItem>
              ))}
            </TextField>
            <TextField label="Ad" value={form.name} onChange={set('name')} required placeholder="Örn. Aylık erişilebilirlik" error={Boolean(fieldErrors.name)} helperText={fieldErrors.name} />
            <TextField select label="SLI türü" value={form.sliType} onChange={set('sliType')}>
              {options(sliType).map((o) => (
                <MenuItem key={o.value} value={o.value}>
                  {o.label}
                </MenuItem>
              ))}
            </TextField>
            <Stack direction="row" spacing={2}>
              <TextField
                label="Hedef"
                type="number"
                value={form.targetPercent}
                onChange={set('targetPercent')}
                slotProps={{ input: { startAdornment: <InputAdornment position="start">%</InputAdornment> }, htmlInput: { min: 50, max: 99.999, step: 0.1 } }}
                error={Boolean(fieldErrors.targetPercent)}
                helperText={fieldErrors.targetPercent || `Hata bütçesi: kontrollerin %${budget.toFixed(3).replace(/\.?0+$/, '')}'i`}
                fullWidth
              />
              <TextField
                label="Pencere"
                type="number"
                value={form.windowDays}
                onChange={set('windowDays')}
                slotProps={{ input: { endAdornment: <InputAdornment position="end">gün</InputAdornment> }, htmlInput: { min: 1, max: 30 } }}
                error={Boolean(fieldErrors.windowDays)}
                helperText={fieldErrors.windowDays || 'En fazla 30 gün (kontrol geçmişi süresi).'}
                fullWidth
              />
            </Stack>
            {form.sliType === 'LATENCY' && (
              <TextField
                label="Gecikme eşiği"
                type="number"
                value={form.latencyThresholdMs}
                onChange={set('latencyThresholdMs')}
                slotProps={{ input: { endAdornment: <InputAdornment position="end">ms</InputAdornment> }, htmlInput: { min: 1 } }}
                error={Boolean(fieldErrors.latencyThresholdMs)}
                helperText={fieldErrors.latencyThresholdMs || 'Bu sürenin altındaki yanıtlar "iyi" sayılır.'}
              />
            )}
            <TextField label="Açıklama" value={form.description} onChange={set('description')} multiline minRows={2} />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose}>Vazgeç</Button>
          <Button type="submit" variant="contained" disabled={mutation.isPending || !form.name.trim() || !form.serviceId}>
            {editing ? 'Kaydet' : 'Ekle'}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}
