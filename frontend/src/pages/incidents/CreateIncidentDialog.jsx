import { useState } from 'react'
import { useNavigate } from 'react-router'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogTitle from '@mui/material/DialogTitle'
import MenuItem from '@mui/material/MenuItem'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import { api } from '../../api/client'
import AssigneeSelect from '../../components/AssigneeSelect'
import { useNotify } from '../../components/Notifier'
import { incidentPriority, options } from '../../utils/labels'
import { fromLocalInputValue } from '../../utils/format'

export default function CreateIncidentDialog({ onClose }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const notify = useNotify()
  const [form, setForm] = useState({ title: '', description: '', priority: 'HIGH', assigneeId: null, startedAt: '' })
  const set = (key) => (event) => setForm((current) => ({ ...current, [key]: event.target.value }))

  const mutation = useMutation({
    mutationFn: () =>
      api.post('/incidents', {
        title: form.title.trim(),
        description: form.description.trim() || null,
        priority: form.priority,
        assigneeId: form.assigneeId,
        startedAt: fromLocalInputValue(form.startedAt),
      }),
    onSuccess: (incident) => {
      queryClient.invalidateQueries({ queryKey: ['incidents'] })
      queryClient.invalidateQueries({ queryKey: ['dashboard'] })
      notify(`Incident #${incident.id} açıldı.`)
      navigate(`/incidents/${incident.id}`)
    },
  })
  const fieldErrors = mutation.error?.fieldErrors || {}

  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <form
        onSubmit={(event) => {
          event.preventDefault()
          mutation.mutate()
        }}
        noValidate
      >
        <DialogTitle>Yeni incident</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {mutation.error && !Object.keys(fieldErrors).length && <Alert severity="error">{mutation.error.message}</Alert>}
            <TextField
              label="Başlık"
              value={form.title}
              onChange={set('title')}
              required
              autoFocus
              placeholder="Örn. Sipariş servisi yanıt vermiyor"
              error={Boolean(fieldErrors.title)}
              helperText={fieldErrors.title}
            />
            <TextField label="Açıklama" value={form.description} onChange={set('description')} multiline minRows={3} />
            <TextField select label="Öncelik" value={form.priority} onChange={set('priority')}>
              {options(incidentPriority).map((o) => (
                <MenuItem key={o.value} value={o.value}>
                  {o.label}
                </MenuItem>
              ))}
            </TextField>
            <AssigneeSelect
              value={form.assigneeId}
              onChange={(assigneeId) => setForm((current) => ({ ...current, assigneeId }))}
              error={Boolean(fieldErrors.assigneeId)}
              helperText={fieldErrors.assigneeId}
            />
            <TextField
              label="Başlangıç zamanı"
              type="datetime-local"
              value={form.startedAt}
              onChange={set('startedAt')}
              error={Boolean(fieldErrors.startedAt)}
              helperText={fieldErrors.startedAt || 'Boş bırakılırsa şimdi. Sorun daha önce başladıysa girin.'}
              slotProps={{ inputLabel: { shrink: true } }}
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose}>Vazgeç</Button>
          <Button type="submit" variant="contained" disabled={mutation.isPending || !form.title.trim()}>
            Aç
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}
