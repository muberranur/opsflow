import { useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogTitle from '@mui/material/DialogTitle'
import FormControlLabel from '@mui/material/FormControlLabel'
import MenuItem from '@mui/material/MenuItem'
import Stack from '@mui/material/Stack'
import Switch from '@mui/material/Switch'
import TextField from '@mui/material/TextField'
import { api } from '../../api/client'
import { useNotify } from '../../components/Notifier'
import { environment, options } from '../../utils/labels'

const empty = { name: '', environment: 'PRODUCTION', healthUrl: '', ownerTeam: '', description: '', enabled: true }

// Servis ekleme / düzenleme (yalnızca Admin)
export default function ServiceFormDialog({ open, service, onClose }) {
  const editing = Boolean(service)
  const queryClient = useQueryClient()
  const notify = useNotify()
  const [form, setForm] = useState(() =>
    service
      ? {
          name: service.name,
          environment: service.environment,
          healthUrl: service.healthUrl,
          ownerTeam: service.ownerTeam ?? '',
          description: service.description ?? '',
          enabled: service.enabled,
        }
      : empty,
  )

  const mutation = useMutation({
    mutationFn: (body) => (editing ? api.patch(`/services/${service.id}`, body) : api.post('/services', body)),
    onSuccess: (saved) => {
      queryClient.invalidateQueries({ queryKey: ['services'] })
      queryClient.invalidateQueries({ queryKey: ['dashboard'] })
      notify(editing ? 'Servis güncellendi.' : `${saved.name} envantere eklendi.`)
      onClose(saved)
    },
  })

  const fieldErrors = mutation.error?.fieldErrors || {}
  const set = (key) => (event) =>
    setForm((current) => ({ ...current, [key]: key === 'enabled' ? event.target.checked : event.target.value }))

  function handleSubmit(event) {
    event.preventDefault()
    mutation.mutate({
      ...form,
      name: form.name.trim(),
      healthUrl: form.healthUrl.trim(),
      ownerTeam: form.ownerTeam.trim() || null,
      description: form.description.trim() || null,
    })
  }

  return (
    <Dialog open={open} onClose={() => onClose()} maxWidth="sm" fullWidth>
      <form onSubmit={handleSubmit} noValidate>
        <DialogTitle>{editing ? 'Servisi düzenle' : 'Servis ekle'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {mutation.error && !Object.keys(fieldErrors).length && <Alert severity="error">{mutation.error.message}</Alert>}
            <TextField
              label="Servis adı"
              value={form.name}
              onChange={set('name')}
              required
              autoFocus
              error={Boolean(fieldErrors.name)}
              helperText={fieldErrors.name || 'Prometheus alarmlarındaki "service" etiketiyle eşleşir.'}
            />
            <TextField select label="Ortam" value={form.environment} onChange={set('environment')}>
              {options(environment).map((o) => (
                <MenuItem key={o.value} value={o.value}>
                  {o.label}
                </MenuItem>
              ))}
            </TextField>
            <TextField
              label="Health URL"
              value={form.healthUrl}
              onChange={set('healthUrl')}
              required
              placeholder="http://servis:8080/actuator/health"
              error={Boolean(fieldErrors.healthUrl)}
              helperText={fieldErrors.healthUrl || 'Backend bu adrese 30 saniyede bir istek atar; 2xx yanıt sağlıklı sayılır.'}
            />
            <TextField
              label="Sorumlu ekip"
              value={form.ownerTeam}
              onChange={set('ownerTeam')}
              error={Boolean(fieldErrors.ownerTeam)}
              helperText={fieldErrors.ownerTeam}
            />
            <TextField label="Açıklama" value={form.description} onChange={set('description')} multiline minRows={2} />
            {editing && (
              <FormControlLabel
                control={<Switch checked={form.enabled} onChange={set('enabled')} />}
                label={form.enabled ? 'Aktif: sağlık kontrolü yapılıyor' : 'Pasif: izlenmiyor, açık sağlık alarmları kapanır'}
              />
            )}
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => onClose()}>Vazgeç</Button>
          <Button type="submit" variant="contained" disabled={mutation.isPending || !form.name.trim() || !form.healthUrl.trim()}>
            {editing ? 'Kaydet' : 'Ekle'}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}
