import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import Avatar from '@mui/material/Avatar'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import FlagRounded from '@mui/icons-material/FlagRounded'
import NotesRounded from '@mui/icons-material/NotesRounded'
import SwapHorizRounded from '@mui/icons-material/SwapHorizRounded'
import PriorityHighRounded from '@mui/icons-material/PriorityHighRounded'
import PersonRounded from '@mui/icons-material/PersonRounded'
import { api } from '../../api/client'
import { incidentTimelineQuery } from '../../api/queries'
import { useAuth } from '../../auth/AuthContext'
import { useNotify } from '../../components/Notifier'
import { Empty, ErrorState, Loading } from '../../components/QueryState'
import { describeTimelineEntry, incidentUpdateType } from '../../utils/labels'
import { formatDateTime, formatRelative } from '../../utils/format'

const icons = {
  CREATED: <FlagRounded fontSize="small" />,
  NOTE: <NotesRounded fontSize="small" />,
  STATUS_CHANGE: <SwapHorizRounded fontSize="small" />,
  PRIORITY_CHANGE: <PriorityHighRounded fontSize="small" />,
  ASSIGNMENT: <PersonRounded fontSize="small" />,
}

// Zaman çizelgesi: açılış, durum/öncelik/atama değişiklikleri ve müdahale notları
export default function Timeline({ incidentId }) {
  const { canOperate } = useAuth()
  const queryClient = useQueryClient()
  const notify = useNotify()
  const [note, setNote] = useState('')
  const { data, isPending, error, refetch } = useQuery(incidentTimelineQuery(incidentId))

  const addNote = useMutation({
    mutationFn: () => api.post(`/incidents/${incidentId}/updates`, { note: note.trim() }),
    onSuccess: () => {
      setNote('')
      queryClient.invalidateQueries({ queryKey: ['incidents', incidentId] })
      notify('Not eklendi.')
    },
    onError: (err) => notify(err.message, 'error'),
  })

  return (
    <div>
      {canOperate && (
        <Stack
          component="form"
          spacing={1}
          sx={{ mb: 3 }}
          onSubmit={(event) => {
            event.preventDefault()
            addNote.mutate()
          }}
        >
          <TextField
            label="Müdahale notu ekle"
            placeholder="Ne gözlemlendi, ne yapıldı?"
            value={note}
            onChange={(e) => setNote(e.target.value)}
            multiline
            minRows={2}
            fullWidth
          />
          <Box>
            <Button type="submit" variant="contained" disabled={!note.trim() || addNote.isPending}>
              Not ekle
            </Button>
          </Box>
        </Stack>
      )}

      {isPending ? (
        <Loading />
      ) : error ? (
        <ErrorState error={error} onRetry={refetch} />
      ) : data.length === 0 ? (
        <Empty>Kayıt yok.</Empty>
      ) : (
        <Stack component="ol" spacing={0} sx={{ listStyle: 'none', p: 0, m: 0 }} aria-label="Zaman çizelgesi">
          {[...data].reverse().map((entry, index, all) => (
            <Stack component="li" key={entry.id} direction="row" spacing={2}>
              <Stack sx={{ alignItems: 'center' }}>
                <Avatar
                  sx={{
                    width: 32,
                    height: 32,
                    bgcolor: entry.type === 'NOTE' ? 'primary.main' : 'action.selected',
                    color: entry.type === 'NOTE' ? 'primary.contrastText' : 'text.primary',
                  }}
                >
                  {icons[entry.type]}
                </Avatar>
                {index < all.length - 1 && <Box sx={{ flex: 1, width: 2, bgcolor: 'divider', my: 0.5 }} />}
              </Stack>
              <Box sx={{ pb: 2.5, minWidth: 0 }}>
                <Typography variant="body2" sx={{ color: 'text.secondary' }}>
                  <strong>{incidentUpdateType[entry.type]}</strong> · {entry.authorEmail || 'sistem'} ·{' '}
                  <span title={formatDateTime(entry.createdAt)}>{formatRelative(entry.createdAt)}</span>
                </Typography>
                <Typography sx={{ whiteSpace: 'pre-line', wordBreak: 'break-word' }}>{describeTimelineEntry(entry)}</Typography>
              </Box>
            </Stack>
          ))}
        </Stack>
      )}
    </div>
  )
}
