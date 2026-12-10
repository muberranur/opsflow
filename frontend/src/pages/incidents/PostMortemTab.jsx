import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Checkbox from '@mui/material/Checkbox'
import IconButton from '@mui/material/IconButton'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import Tooltip from '@mui/material/Tooltip'
import Typography from '@mui/material/Typography'
import AddRounded from '@mui/icons-material/AddRounded'
import DeleteOutlineRounded from '@mui/icons-material/DeleteOutlineRounded'
import { api } from '../../api/client'
import { postMortemQuery } from '../../api/queries'
import { useAuth } from '../../auth/AuthContext'
import AssigneeSelect from '../../components/AssigneeSelect'
import { useNotify } from '../../components/Notifier'
import { ErrorState, Loading } from '../../components/QueryState'
import { formatDateTime } from '../../utils/format'
import { useUserNames } from '../../utils/useUsers'

const sections = [
  { key: 'summary', label: 'Özet', hint: 'Ne oldu? İki üç cümle.', rows: 2 },
  { key: 'impact', label: 'Etki', hint: 'Kim, ne kadar süre, nasıl etkilendi?', required: true, rows: 3 },
  { key: 'rootCause', label: 'Kök neden', hint: 'Sorunun temel nedeni (belirti değil).', required: true, rows: 3 },
  { key: 'resolution', label: 'Çözüm', hint: 'Hizmet nasıl geri geldi?', required: true, rows: 3 },
  { key: 'lessonsLearned', label: 'Çıkarılan dersler', hint: 'Neler iyi gitti, neler gitmedi?', rows: 3 },
]

function toForm(postMortem) {
  return {
    summary: postMortem?.summary ?? '',
    impact: postMortem?.impact ?? '',
    rootCause: postMortem?.rootCause ?? '',
    resolution: postMortem?.resolution ?? '',
    lessonsLearned: postMortem?.lessonsLearned ?? '',
    actionItems: (postMortem?.actionItems ?? []).map((item) => ({ ...item, ownerId: item.ownerId ?? null, dueDate: item.dueDate ?? '' })),
  }
}

function ReadOnly({ postMortem }) {
  const userName = useUserNames()
  return (
    <Stack spacing={2.5}>
      {sections.map((section) =>
        postMortem[section.key] ? (
          <div key={section.key}>
            <Typography variant="h6" component="h3">
              {section.label}
            </Typography>
            <Typography sx={{ whiteSpace: 'pre-line' }}>{postMortem[section.key]}</Typography>
          </div>
        ) : null,
      )}
      <div>
        <Typography variant="h6" component="h3">
          Aksiyonlar
        </Typography>
        {postMortem.actionItems.length === 0 ? (
          <Typography sx={{ color: 'text.secondary' }}>Aksiyon yok.</Typography>
        ) : (
          <Stack component="ul" sx={{ pl: 2.5, m: 0 }}>
            {postMortem.actionItems.map((item, index) => (
              <li key={index}>
                <Typography sx={{ textDecoration: item.done ? 'line-through' : 'none' }}>
                  {item.done ? '✓ ' : ''}
                  {item.description}
                  <Typography component="span" variant="body2" sx={{ color: 'text.secondary' }}>
                    {item.ownerId && ` · ${userName(item.ownerId)}`}
                    {item.dueDate && ` · son tarih ${item.dueDate}`}
                  </Typography>
                </Typography>
              </li>
            ))}
          </Stack>
        )}
      </div>
    </Stack>
  )
}

function Editor({ incidentId, postMortem }) {
  const queryClient = useQueryClient()
  const notify = useNotify()
  const [form, setForm] = useState(() => toForm(postMortem))

  const save = useMutation({
    mutationFn: () =>
      api.put(`/incidents/${incidentId}/postmortem`, {
        summary: form.summary.trim() || null,
        impact: form.impact.trim(),
        rootCause: form.rootCause.trim(),
        resolution: form.resolution.trim(),
        lessonsLearned: form.lessonsLearned.trim() || null,
        actionItems: form.actionItems
          .filter((item) => item.description.trim())
          .map((item) => ({ description: item.description.trim(), ownerId: item.ownerId, dueDate: item.dueDate || null, done: item.done })),
      }),
    onSuccess: (saved) => {
      queryClient.setQueryData(['incidents', incidentId, 'postmortem'], saved)
      notify('Post-mortem kaydedildi.')
    },
  })

  const fieldErrors = save.error?.fieldErrors || {}
  const setItem = (index, patch) =>
    setForm((current) => ({
      ...current,
      actionItems: current.actionItems.map((item, i) => (i === index ? { ...item, ...patch } : item)),
    }))
  const missing = ['impact', 'rootCause', 'resolution'].some((key) => !form[key].trim())

  return (
    <Stack
      component="form"
      spacing={2.5}
      onSubmit={(event) => {
        event.preventDefault()
        save.mutate()
      }}
      noValidate
    >
      {save.error && !Object.keys(fieldErrors).length && <Alert severity="error">{save.error.message}</Alert>}
      {sections.map((section) => (
        <TextField
          key={section.key}
          label={section.label}
          value={form[section.key]}
          onChange={(e) => setForm((current) => ({ ...current, [section.key]: e.target.value }))}
          required={section.required}
          multiline
          minRows={section.rows}
          error={Boolean(fieldErrors[section.key])}
          helperText={fieldErrors[section.key] || section.hint}
          fullWidth
        />
      ))}

      <div>
        <Typography variant="h6" component="h3" sx={{ mb: 1 }}>
          Aksiyonlar
        </Typography>
        <Stack spacing={1.5}>
          {form.actionItems.map((item, index) => (
            <Stack key={index} direction={{ xs: 'column', md: 'row' }} spacing={1} sx={{ alignItems: { md: 'center' } }}>
              <Tooltip title="Tamamlandı">
                <Checkbox checked={item.done} onChange={(e) => setItem(index, { done: e.target.checked })} />
              </Tooltip>
              <TextField
                size="small"
                label="Aksiyon"
                value={item.description}
                onChange={(e) => setItem(index, { description: e.target.value })}
                sx={{ flex: 3 }}
              />
              <Box sx={{ flex: 1, minWidth: 180 }}>
                <AssigneeSelect size="small" label="Sorumlu" value={item.ownerId} onChange={(ownerId) => setItem(index, { ownerId })} />
              </Box>
              <TextField
                size="small"
                type="date"
                label="Son tarih"
                value={item.dueDate}
                onChange={(e) => setItem(index, { dueDate: e.target.value })}
                slotProps={{ inputLabel: { shrink: true } }}
              />
              <Tooltip title="Aksiyonu kaldır">
                <IconButton
                  onClick={() => setForm((current) => ({ ...current, actionItems: current.actionItems.filter((_, i) => i !== index) }))}
                  aria-label="Aksiyonu kaldır"
                >
                  <DeleteOutlineRounded />
                </IconButton>
              </Tooltip>
            </Stack>
          ))}
          <Box>
            <Button
              startIcon={<AddRounded />}
              onClick={() =>
                setForm((current) => ({
                  ...current,
                  actionItems: [...current.actionItems, { description: '', ownerId: null, dueDate: '', done: false }],
                }))
              }
            >
              Aksiyon ekle
            </Button>
          </Box>
        </Stack>
      </div>

      <Stack direction="row" spacing={2} sx={{ alignItems: 'center' }}>
        <Button type="submit" variant="contained" disabled={save.isPending || missing}>
          Kaydet
        </Button>
        {postMortem && (
          <Typography variant="body2" sx={{ color: 'text.secondary' }}>
            Son kayıt: {formatDateTime(postMortem.updatedAt)}
          </Typography>
        )}
      </Stack>
    </Stack>
  )
}

export default function PostMortemTab({ incident }) {
  const { canOperate } = useAuth()
  const resolved = incident.status === 'RESOLVED' || incident.status === 'CLOSED'
  const { data, isPending, error, refetch } = useQuery({ ...postMortemQuery(incident.id), enabled: resolved })

  if (!resolved) {
    return <Alert severity="info">Post-mortem, incident çözüldükten (Çözüldü / Kapatıldı) sonra yazılır.</Alert>
  }
  if (isPending) {
    return <Loading />
  }
  if (error) {
    return <ErrorState error={error} onRetry={refetch} />
  }
  if (!canOperate) {
    return data ? <ReadOnly postMortem={data} /> : <Alert severity="info">Bu incident için henüz post-mortem yazılmamış.</Alert>
  }
  return (
    <>
      {!data && (
        <Alert severity="info" sx={{ mb: 2 }}>
          Henüz post-mortem yok. Suçlayıcı olmayan bir dille, sistemin neden buna izin verdiğine odaklanın.
        </Alert>
      )}
      <Editor key={data?.updatedAt ?? 'new'} incidentId={incident.id} postMortem={data} />
    </>
  )
}
