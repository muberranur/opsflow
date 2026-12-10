import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import CardHeader from '@mui/material/CardHeader'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogContentText from '@mui/material/DialogContentText'
import DialogTitle from '@mui/material/DialogTitle'
import FormControlLabel from '@mui/material/FormControlLabel'
import Grid from '@mui/material/Grid'
import Radio from '@mui/material/Radio'
import RadioGroup from '@mui/material/RadioGroup'
import Stack from '@mui/material/Stack'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableContainer from '@mui/material/TableContainer'
import TableHead from '@mui/material/TableHead'
import TableRow from '@mui/material/TableRow'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import { api } from '../../api/client'
import { backupSummaryQuery, backupsQuery } from '../../api/queries'
import { useAuth } from '../../auth/AuthContext'
import { useNotify } from '../../components/Notifier'
import { Empty, ErrorState, Loading } from '../../components/QueryState'
import StatusChip from '../../components/StatusChip'
import { backupStatus } from '../../utils/labels'
import { formatBytes, formatDateTime, formatDuration, formatRelative } from '../../utils/format'

const RPO_HOURS = 24

function RestoreTestDialog({ backup, onClose }) {
  const queryClient = useQueryClient()
  const notify = useNotify()
  const [result, setResult] = useState('true')
  const [notes, setNotes] = useState('')
  const save = useMutation({
    mutationFn: () => api.patch(`/backups/${backup.id}`, { restoreSucceeded: result === 'true', restoreNotes: notes.trim() || null }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['backups'] })
      queryClient.invalidateQueries({ queryKey: ['dashboard'] })
      notify('Geri yükleme testi kaydedildi.')
      onClose()
    },
    onError: (err) => notify(err.message, 'error'),
  })
  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>Geri yükleme testini kaydet</DialogTitle>
      <DialogContent>
        <DialogContentText sx={{ mb: 2 }}>
          {backup.target} · {formatDateTime(backup.startedAt)} yedeği. Otomatik tatbikat için:{' '}
          <code>docker compose exec backup /scripts/restore-test.sh</code>
        </DialogContentText>
        <RadioGroup row value={result} onChange={(e) => setResult(e.target.value)}>
          <FormControlLabel value="true" control={<Radio />} label="Başarılı" />
          <FormControlLabel value="false" control={<Radio />} label="Başarısız" />
        </RadioGroup>
        <TextField label="Notlar" value={notes} onChange={(e) => setNotes(e.target.value)} multiline minRows={2} fullWidth sx={{ mt: 1 }} placeholder="Ör. 12 tablo geri yüklendi, 4 dk sürdü" />
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Vazgeç</Button>
        <Button variant="contained" onClick={() => save.mutate()} disabled={save.isPending}>
          Kaydet
        </Button>
      </DialogActions>
    </Dialog>
  )
}

export default function BackupsSection() {
  const { canOperate } = useAuth()
  const summary = useQuery(backupSummaryQuery())
  const history = useQuery(backupsQuery({ size: 10 }))
  const [restoreFor, setRestoreFor] = useState(null)

  return (
    <>
      <Typography variant="h5" component="h2" sx={{ mt: 5, mb: 0.5 }}>
        Yedekleme ve geri yükleme
      </Typography>
      <Typography variant="body2" sx={{ color: 'text.secondary', mb: 2 }}>
        Laboratuvar hedefleri: RPO {RPO_HOURS} saat (en fazla bir günlük veri kaybı), RTO 30 dakika (FR-15).
      </Typography>

      {summary.isPending ? (
        <Loading />
      ) : summary.error ? (
        <ErrorState error={summary.error} onRetry={summary.refetch} />
      ) : summary.data.length === 0 ? (
        <Card>
          <CardContent>
            <Empty>Henüz yedek kaydı yok. Yedekleme container'ı ilk yedeği başlangıçtan kısa süre sonra alır.</Empty>
          </CardContent>
        </Card>
      ) : (
        <Grid container spacing={2} sx={{ mb: 2 }}>
          {summary.data.map((target) => {
            const late = target.hoursSinceLastSuccess === null || target.hoursSinceLastSuccess > RPO_HOURS + 2
            return (
              <Grid key={target.target} size={{ xs: 12, md: 6 }}>
                <Card sx={{ height: '100%' }}>
                  <CardHeader
                    title={target.target}
                    action={<StatusChip map={{ OK: { label: 'RPO içinde', tone: 'good' }, LATE: { label: 'Yedek gecikti', tone: 'critical' } }} value={late ? 'LATE' : 'OK'} />}
                  />
                  <CardContent sx={{ pt: 0 }}>
                    <Stack spacing={1}>
                      <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
                        <Typography>
                          <strong>Son çalışma:</strong> {formatRelative(target.lastRun?.startedAt)}
                        </Typography>
                        <StatusChip map={backupStatus} value={target.lastRun?.status} />
                      </Stack>
                      <Typography>
                        <strong>Son başarılı:</strong>{' '}
                        {target.lastSuccess
                          ? `${formatDateTime(target.lastSuccess.finishedAt ?? target.lastSuccess.startedAt)} (${formatRelative(target.lastSuccess.finishedAt ?? target.lastSuccess.startedAt)}, ${formatBytes(target.lastSuccess.sizeBytes)})`
                          : 'yok'}
                      </Typography>
                      <Typography>
                        <strong>Son geri yükleme testi:</strong>{' '}
                        {target.lastRestoreTest
                          ? `${formatRelative(target.lastRestoreTest.restoreTestedAt)} · ${target.lastRestoreTest.restoreSucceeded ? 'başarılı' : 'BAŞARISIZ'}`
                          : 'hiç yapılmadı'}
                      </Typography>
                      {target.lastRestoreTest?.restoreNotes && (
                        <Typography variant="body2" sx={{ color: 'text.secondary' }}>
                          {target.lastRestoreTest.restoreNotes}
                        </Typography>
                      )}
                    </Stack>
                  </CardContent>
                </Card>
              </Grid>
            )
          })}
        </Grid>
      )}

      <Card>
        <CardHeader title="Son yedekleme çalışmaları" />
        {history.error ? (
          <CardContent>
            <ErrorState error={history.error} onRetry={history.refetch} />
          </CardContent>
        ) : (
          <TableContainer>
            <Table size="small" aria-label="Yedekleme çalışmaları">
              <TableHead>
                <TableRow>
                  <TableCell>Hedef</TableCell>
                  <TableCell>Başladı</TableCell>
                  <TableCell>Durum</TableCell>
                  <TableCell align="right">Süre</TableCell>
                  <TableCell align="right">Boyut</TableCell>
                  <TableCell>Geri yükleme testi</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {history.isPending ? (
                  <TableRow>
                    <TableCell colSpan={6}>
                      <Loading />
                    </TableCell>
                  </TableRow>
                ) : history.data.content.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={6}>
                      <Empty>Kayıt yok.</Empty>
                    </TableCell>
                  </TableRow>
                ) : (
                  history.data.content.map((backup) => (
                    <TableRow key={backup.id}>
                      <TableCell>{backup.target}</TableCell>
                      <TableCell>{formatDateTime(backup.startedAt)}</TableCell>
                      <TableCell>
                        <StatusChip map={backupStatus} value={backup.status} />
                        {backup.status === 'FAILED' && backup.message && (
                          <Typography variant="caption" component="div" sx={{ color: 'text.secondary' }}>
                            {backup.message}
                          </Typography>
                        )}
                      </TableCell>
                      <TableCell align="right">{formatDuration(backup.durationSeconds)}</TableCell>
                      <TableCell align="right">{formatBytes(backup.sizeBytes)}</TableCell>
                      <TableCell>
                        {backup.restoreTestedAt ? (
                          `${backup.restoreSucceeded ? 'Başarılı' : 'Başarısız'} · ${formatRelative(backup.restoreTestedAt)}`
                        ) : canOperate && backup.status === 'SUCCEEDED' ? (
                          <Button size="small" onClick={() => setRestoreFor(backup)}>
                            Test sonucu gir
                          </Button>
                        ) : (
                          '-'
                        )}
                      </TableCell>
                    </TableRow>
                  ))
                )}
              </TableBody>
            </Table>
          </TableContainer>
        )}
      </Card>

      {restoreFor && <RestoreTestDialog backup={restoreFor} onClose={() => setRestoreFor(null)} />}
    </>
  )
}
