import { useState } from 'react'
import { useNavigate } from 'react-router'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogContentText from '@mui/material/DialogContentText'
import DialogTitle from '@mui/material/DialogTitle'
import MenuItem from '@mui/material/MenuItem'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import { api } from '../../api/client'
import AssigneeSelect from '../../components/AssigneeSelect'
import { useNotify } from '../../components/Notifier'
import { incidentPriority, options } from '../../utils/labels'

const severityToPriority = { CRITICAL: 'CRITICAL', WARNING: 'HIGH', INFO: 'MEDIUM' }

// Alarm bir sinyaldir; müdahale gerekiyorsa ondan incident açılır ve ikisi bağlanır
export default function CreateIncidentDialog({ alert, onClose }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const notify = useNotify()
  const [title, setTitle] = useState(alert.title)
  const [priority, setPriority] = useState(severityToPriority[alert.severity] ?? 'HIGH')
  const [assigneeId, setAssigneeId] = useState(null)

  const mutation = useMutation({
    mutationFn: () => api.post(`/alerts/${alert.id}/incident`, { title: title.trim(), priority, assigneeId }),
    onSuccess: (incident) => {
      queryClient.invalidateQueries({ queryKey: ['alerts'] })
      queryClient.invalidateQueries({ queryKey: ['incidents'] })
      queryClient.invalidateQueries({ queryKey: ['dashboard'] })
      notify(`Incident #${incident.id} açıldı.`)
      navigate(`/incidents/${incident.id}`)
    },
  })

  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>Alarmdan incident aç</DialogTitle>
      <DialogContent>
        <DialogContentText sx={{ mb: 2 }}>
          Incident, alarmın başlangıç zamanıyla açılır ve alarma bağlanır. Açık alarm onaylanmış sayılır.
        </DialogContentText>
        <Stack spacing={2}>
          {mutation.error && <Alert severity="error">{mutation.error.message}</Alert>}
          <TextField label="Başlık" value={title} onChange={(e) => setTitle(e.target.value)} required fullWidth />
          <TextField select label="Öncelik" value={priority} onChange={(e) => setPriority(e.target.value)} fullWidth>
            {options(incidentPriority).map((o) => (
              <MenuItem key={o.value} value={o.value}>
                {o.label}
              </MenuItem>
            ))}
          </TextField>
          <AssigneeSelect value={assigneeId} onChange={setAssigneeId} />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Vazgeç</Button>
        <Button variant="contained" onClick={() => mutation.mutate()} disabled={mutation.isPending || !title.trim()}>
          Incident aç
        </Button>
      </DialogActions>
    </Dialog>
  )
}
