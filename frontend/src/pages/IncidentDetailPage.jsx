import { useState } from 'react'
import { Link as RouterLink, useNavigate, useParams, useSearchParams } from 'react-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogTitle from '@mui/material/DialogTitle'
import Grid from '@mui/material/Grid'
import MenuItem from '@mui/material/MenuItem'
import Stack from '@mui/material/Stack'
import Tab from '@mui/material/Tab'
import Tabs from '@mui/material/Tabs'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import ArrowBackRounded from '@mui/icons-material/ArrowBackRounded'
import DeleteOutlineRounded from '@mui/icons-material/DeleteOutlineRounded'
import EditRounded from '@mui/icons-material/EditRounded'
import { api } from '../api/client'
import { incidentQuery } from '../api/queries'
import { useAuth } from '../auth/AuthContext'
import AssigneeSelect from '../components/AssigneeSelect'
import ConfirmDialog from '../components/ConfirmDialog'
import { useNotify } from '../components/Notifier'
import { ErrorState, Loading } from '../components/QueryState'
import StatusChip from '../components/StatusChip'
import { incidentPriority, incidentStatus, labelOf, options } from '../utils/labels'
import { durationBetween, formatDateTime } from '../utils/format'
import { useUserNames } from '../utils/useUsers'
import PostMortemTab from './incidents/PostMortemTab'
import Timeline from './incidents/Timeline'

function Field({ label, children }) {
  return (
    <div>
      <Typography variant="caption" sx={{ color: 'text.secondary' }}>
        {label}
      </Typography>
      <Typography component="div">{children}</Typography>
    </div>
  )
}

// Durum "çözüldü" yapılırken çözüm notu istenir; not zaman çizelgesine düşer
function StatusDialog({ incident, status, onClose, onSubmit, busy }) {
  const [note, setNote] = useState('')
  const resolving = status === 'RESOLVED' || status === 'CLOSED'
  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>
        Durum: {labelOf(incidentStatus, incident.status)} → {labelOf(incidentStatus, status)}
      </DialogTitle>
      <DialogContent>
        <TextField
          label={resolving ? 'Çözüm notu' : 'Not (isteğe bağlı)'}
          placeholder={resolving ? 'Sorun nasıl giderildi?' : ''}
          value={note}
          onChange={(e) => setNote(e.target.value)}
          multiline
          minRows={3}
          fullWidth
          autoFocus
          sx={{ mt: 1 }}
          helperText={resolving ? 'Zaman çizelgesine eklenir; ardından post-mortem yazabilirsiniz.' : undefined}
        />
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Vazgeç</Button>
        <Button variant="contained" disabled={busy || (resolving && !note.trim())} onClick={() => onSubmit(note.trim())}>
          Güncelle
        </Button>
      </DialogActions>
    </Dialog>
  )
}

function EditDialog({ incident, onClose, onSubmit, busy, error }) {
  const [title, setTitle] = useState(incident.title)
  const [description, setDescription] = useState(incident.description ?? '')
  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>Incident'ı düzenle</DialogTitle>
      <DialogContent>
        <Stack spacing={2} sx={{ pt: 1 }}>
          {error && <Alert severity="error">{error.message}</Alert>}
          <TextField label="Başlık" value={title} onChange={(e) => setTitle(e.target.value)} required fullWidth />
          <TextField label="Açıklama" value={description} onChange={(e) => setDescription(e.target.value)} multiline minRows={4} fullWidth />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Vazgeç</Button>
        <Button variant="contained" disabled={busy || !title.trim()} onClick={() => onSubmit({ title: title.trim(), description })}>
          Kaydet
        </Button>
      </DialogActions>
    </Dialog>
  )
}

export default function IncidentDetailPage() {
  const id = Number(useParams().id)
  const { canOperate, isAdmin } = useAuth()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const notify = useNotify()
  const userName = useUserNames()
  const [params, setParams] = useSearchParams()
  const tab = params.get('tab') || 'timeline'
  const [pendingStatus, setPendingStatus] = useState(null)
  const [editing, setEditing] = useState(false)
  const [deleting, setDeleting] = useState(false)

  const { data: incident, isPending, error, refetch } = useQuery(incidentQuery(id))

  const update = useMutation({
    mutationFn: (body) => api.patch(`/incidents/${id}`, body),
    onSuccess: (saved) => {
      queryClient.setQueryData(['incidents', id], saved)
      queryClient.invalidateQueries({ queryKey: ['incidents'] })
      queryClient.invalidateQueries({ queryKey: ['dashboard'] })
      setPendingStatus(null)
      setEditing(false)
      notify('Incident güncellendi.')
    },
    onError: (err) => notify(err.message, 'error'),
  })

  const remove = useMutation({
    mutationFn: () => api.delete(`/incidents/${id}`),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['incidents'] })
      queryClient.invalidateQueries({ queryKey: ['dashboard'] })
      notify(`Incident #${id} silindi.`)
      navigate('/incidents')
    },
    onError: (err) => notify(err.message, 'error'),
  })

  if (isPending) {
    return <Loading />
  }
  if (error) {
    return (
      <Stack spacing={2}>
        <ErrorState error={error} onRetry={error.status === 404 ? undefined : refetch} title="Incident yüklenemedi" />
        <Button component={RouterLink} to="/incidents" startIcon={<ArrowBackRounded />} sx={{ alignSelf: 'flex-start' }}>
          Incident listesine dön
        </Button>
      </Stack>
    )
  }

  const resolved = incident.status === 'RESOLVED' || incident.status === 'CLOSED'

  return (
    <>
      <Button component={RouterLink} to="/incidents" startIcon={<ArrowBackRounded />} sx={{ mb: 1 }}>
        Incident'lar
      </Button>
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ mb: 3, justifyContent: 'space-between' }}>
        <div>
          <Typography variant="h4" component="h1">
            #{incident.id} {incident.title}
          </Typography>
          <Stack direction="row" spacing={1} sx={{ mt: 1 }}>
            <StatusChip map={incidentStatus} value={incident.status} />
            <StatusChip map={incidentPriority} value={incident.priority} />
          </Stack>
        </div>
        <Stack direction="row" spacing={1} sx={{ alignItems: 'flex-start' }}>
          {canOperate && (
            <Button variant="outlined" startIcon={<EditRounded />} onClick={() => setEditing(true)}>
              Düzenle
            </Button>
          )}
          {isAdmin && (
            <Button variant="outlined" color="error" startIcon={<DeleteOutlineRounded />} onClick={() => setDeleting(true)}>
              Sil
            </Button>
          )}
        </Stack>
      </Stack>

      <Grid container spacing={3}>
        <Grid size={{ xs: 12, md: 4 }}>
          <Card>
            <CardContent>
              <Stack spacing={2}>
                {canOperate ? (
                  <>
                    <TextField select label="Durum" value={incident.status} onChange={(e) => setPendingStatus(e.target.value)} fullWidth>
                      {options(incidentStatus).map((o) => (
                        <MenuItem key={o.value} value={o.value}>
                          {o.label}
                        </MenuItem>
                      ))}
                    </TextField>
                    <TextField
                      select
                      label="Öncelik"
                      value={incident.priority}
                      onChange={(e) => update.mutate({ priority: e.target.value })}
                      fullWidth
                    >
                      {options(incidentPriority).map((o) => (
                        <MenuItem key={o.value} value={o.value}>
                          {o.label}
                        </MenuItem>
                      ))}
                    </TextField>
                    <AssigneeSelect
                      value={incident.assigneeId}
                      allowEmpty={incident.assigneeId === null}
                      onChange={(assigneeId) => assigneeId && update.mutate({ assigneeId })}
                    />
                  </>
                ) : (
                  <Field label="Sorumlu">{userName(incident.assigneeId) ?? 'Atanmadı'}</Field>
                )}
                <Field label="Başladı">{formatDateTime(incident.startedAt)}</Field>
                {incident.resolvedAt && <Field label="Çözüldü">{formatDateTime(incident.resolvedAt)}</Field>}
                <Field label={resolved ? 'Toplam süre' : 'Geçen süre'}>
                  {durationBetween(incident.startedAt, incident.resolvedAt ?? new Date())}
                </Field>
                <Field label="Açıklama">
                  <Typography sx={{ whiteSpace: 'pre-line', color: incident.description ? 'text.primary' : 'text.secondary' }}>
                    {incident.description || 'Açıklama yok.'}
                  </Typography>
                </Field>
              </Stack>
            </CardContent>
          </Card>
        </Grid>

        <Grid size={{ xs: 12, md: 8 }}>
          <Card>
            <Tabs
              value={tab}
              onChange={(_, value) => setParams(value === 'timeline' ? {} : { tab: value }, { replace: true })}
              sx={{ borderBottom: 1, borderColor: 'divider', px: 2 }}
            >
              <Tab value="timeline" label="Zaman çizelgesi" />
              <Tab value="postmortem" label="Post-mortem" />
            </Tabs>
            <CardContent>{tab === 'postmortem' ? <PostMortemTab incident={incident} /> : <Timeline incidentId={id} />}</CardContent>
          </Card>
        </Grid>
      </Grid>

      {pendingStatus && pendingStatus !== incident.status && (
        <StatusDialog
          incident={incident}
          status={pendingStatus}
          busy={update.isPending}
          onClose={() => setPendingStatus(null)}
          onSubmit={(note) => update.mutate({ status: pendingStatus, note: note || undefined })}
        />
      )}
      {editing && (
        <EditDialog incident={incident} busy={update.isPending} error={update.error} onClose={() => setEditing(false)} onSubmit={(body) => update.mutate(body)} />
      )}
      <ConfirmDialog
        open={deleting}
        title={`Incident #${id} silinsin mi?`}
        message="Zaman çizelgesi ve post-mortem de silinir. Bu işlem geri alınamaz; kayıt audit loguna yazılır."
        confirmLabel="Sil"
        danger
        busy={remove.isPending}
        onConfirm={() => remove.mutate()}
        onClose={() => setDeleting(false)}
      />
    </>
  )
}
