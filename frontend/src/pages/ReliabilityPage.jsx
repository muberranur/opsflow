import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import IconButton from '@mui/material/IconButton'
import Stack from '@mui/material/Stack'
import Tooltip from '@mui/material/Tooltip'
import Typography from '@mui/material/Typography'
import AddRounded from '@mui/icons-material/AddRounded'
import DeleteOutlineRounded from '@mui/icons-material/DeleteOutlineRounded'
import EditRounded from '@mui/icons-material/EditRounded'
import { api } from '../api/client'
import { sloQuery } from '../api/queries'
import { useAuth } from '../auth/AuthContext'
import ConfirmDialog from '../components/ConfirmDialog'
import Meter from '../components/Meter'
import { useNotify } from '../components/Notifier'
import PageHeader from '../components/PageHeader'
import { Empty, ErrorState, Loading } from '../components/QueryState'
import StatusChip from '../components/StatusChip'
import { labelOf, sliType, sloState } from '../utils/labels'
import { formatMs, formatNumber, formatPercent } from '../utils/format'
import BackupsSection from './reliability/BackupsSection'
import SloFormDialog from './reliability/SloFormDialog'

/**
 * Her SLO bir satır: ad, SLI / hedef ve kalan hata bütçesi ölçeri.
 * Ölçer bütçeyi gösterir (0-100%): SLI'ı 0-100 ölçeğinde çizmek %99,1 ile %99,5'i
 * ayırt edilemez yapardı.
 */
function SloRow({ slo, onEdit, onDelete }) {
  const m = slo.measurement
  const budget = m.errorBudgetRemainingPercent
  const tone = sloState[m.state]?.tone ?? 'neutral'

  return (
    <Box sx={{ p: 2, borderBottom: 1, borderColor: 'divider', '&:last-of-type': { borderBottom: 0 } }}>
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ alignItems: { md: 'center' } }}>
        <Box sx={{ flex: '1 1 260px', minWidth: 0 }}>
          <Typography sx={{ fontWeight: 600 }}>{slo.name}</Typography>
          <Typography variant="body2" sx={{ color: 'text.secondary' }}>
            {slo.serviceName} · {labelOf(sliType, slo.sliType)}
            {slo.sliType === 'LATENCY' && ` ≤ ${formatMs(slo.latencyThresholdMs)}`} · son {slo.windowDays} gün
          </Typography>
        </Box>

        <Box sx={{ flex: '0 0 170px' }}>
          <Typography sx={{ fontWeight: 600, fontVariantNumeric: 'tabular-nums' }}>
            {formatPercent(m.sliPercent, 3)}{' '}
            <Typography component="span" variant="body2" sx={{ color: 'text.secondary' }}>
              / hedef {formatPercent(slo.targetPercent, 3)}
            </Typography>
          </Typography>
          <Typography variant="caption" sx={{ color: 'text.secondary' }}>
            {formatNumber(m.goodChecks)} / {formatNumber(m.totalChecks)} iyi kontrol
          </Typography>
        </Box>

        <Box sx={{ flex: '1 1 220px' }}>
          <Stack direction="row" sx={{ justifyContent: 'space-between', mb: 0.5 }}>
            <Typography variant="body2" sx={{ color: 'text.secondary' }}>
              Kalan hata bütçesi
            </Typography>
            <Typography variant="body2" sx={{ fontWeight: 600, fontVariantNumeric: 'tabular-nums' }}>
              {budget === null ? '-' : budget < 0 ? 'tükendi' : formatPercent(budget, 1)}
            </Typography>
          </Stack>
          <Meter value={budget === null ? null : Math.max(0, budget)} tone={tone} label={budget !== null && budget < 0 ? 'Hata bütçesi tükendi' : `Kalan hata bütçesi ${formatPercent(budget, 1)}`} />
        </Box>

        <Stack direction="row" spacing={1} sx={{ alignItems: 'center', flex: '0 0 auto' }}>
          <StatusChip map={sloState} value={m.state} />
          {onEdit && (
            <>
              <Tooltip title="Düzenle">
                <IconButton size="small" onClick={() => onEdit(slo)} aria-label={`${slo.name} düzenle`}>
                  <EditRounded fontSize="small" />
                </IconButton>
              </Tooltip>
              <Tooltip title="Sil">
                <IconButton size="small" onClick={() => onDelete(slo)} aria-label={`${slo.name} sil`}>
                  <DeleteOutlineRounded fontSize="small" />
                </IconButton>
              </Tooltip>
            </>
          )}
        </Stack>
      </Stack>
    </Box>
  )
}

export default function ReliabilityPage() {
  const { isAdmin } = useAuth()
  const queryClient = useQueryClient()
  const notify = useNotify()
  const { data, isPending, error, refetch } = useQuery(sloQuery())
  const [form, setForm] = useState(null)
  const [deleting, setDeleting] = useState(null)

  const remove = useMutation({
    mutationFn: (slo) => api.delete(`/slo/${slo.id}`),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['slo'] })
      queryClient.invalidateQueries({ queryKey: ['dashboard'] })
      notify('SLO silindi.')
      setDeleting(null)
    },
    onError: (err) => notify(err.message, 'error'),
  })

  return (
    <>
      <PageHeader
        title="Güvenilirlik"
        subtitle="SLI / SLO ölçümleri ve yedekleme durumu (FR-12, FR-15)"
        actions={
          isAdmin && (
            <Button variant="contained" startIcon={<AddRounded />} onClick={() => setForm({})}>
              SLO tanımla
            </Button>
          )
        }
      />

      <Alert severity="info" sx={{ mb: 2 }}>
        SLI, OpsFlow'un sağlık kontrollerinden hesaplanır. Hedefler örnek/laboratuvar hedefleridir; gerçek bir SLA taahhüdü değildir.
      </Alert>

      {isPending ? (
        <Loading />
      ) : error ? (
        <ErrorState error={error} onRetry={refetch} />
      ) : data.length === 0 ? (
        <Card>
          <Empty>{isAdmin ? 'Henüz SLO yok. "SLO tanımla" ile bir servis için hedef belirleyin.' : 'Henüz SLO tanımlanmamış.'}</Empty>
        </Card>
      ) : (
        <Card>
          {data.map((slo) => (
            <SloRow key={slo.id} slo={slo} onEdit={isAdmin ? (s) => setForm({ slo: s }) : null} onDelete={setDeleting} />
          ))}
        </Card>
      )}

      <BackupsSection />

      {form && <SloFormDialog slo={form.slo} onClose={() => setForm(null)} />}
      <ConfirmDialog
        open={Boolean(deleting)}
        title="SLO silinsin mi?"
        message={deleting ? `"${deleting.name}" tanımı silinir. Sağlık kontrolü geçmişi etkilenmez.` : ''}
        confirmLabel="Sil"
        danger
        busy={remove.isPending}
        onConfirm={() => remove.mutate(deleting)}
        onClose={() => setDeleting(null)}
      />
    </>
  )
}
