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
import { options, role } from '../../utils/labels'

const roleHints = {
  ADMIN: 'Tüm yetkiler: kullanıcı, servis, SLO ve yapılandırma yönetimi.',
  OPERATOR: 'Günlük operasyon: alarm onaylama, incident açma/güncelleme, post-mortem.',
  VIEWER: 'Salt okunur: dashboard, servis durumu ve raporlar.',
}

export default function UserFormDialog({ user, onClose }) {
  const editing = Boolean(user)
  const queryClient = useQueryClient()
  const notify = useNotify()
  const [form, setForm] = useState({
    name: user?.name ?? '',
    email: user?.email ?? '',
    role: user?.role ?? 'OPERATOR',
    enabled: user?.enabled ?? true,
    password: '',
  })
  const set = (key) => (event) =>
    setForm((current) => ({ ...current, [key]: key === 'enabled' ? event.target.checked : event.target.value }))

  const mutation = useMutation({
    mutationFn: () =>
      editing
        ? api.patch(`/users/${user.id}`, {
            name: form.name.trim(),
            role: form.role,
            enabled: form.enabled,
            password: form.password || undefined,
          })
        : api.post('/users', { name: form.name.trim(), email: form.email.trim(), role: form.role, password: form.password }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['users'] })
      notify(editing ? 'Kullanıcı güncellendi.' : 'Kullanıcı eklendi.')
      onClose()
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
        <DialogTitle>{editing ? 'Kullanıcıyı düzenle' : 'Kullanıcı ekle'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {mutation.error && !Object.keys(fieldErrors).length && <Alert severity="error">{mutation.error.message}</Alert>}
            <TextField label="Ad soyad" value={form.name} onChange={set('name')} required autoFocus error={Boolean(fieldErrors.name)} helperText={fieldErrors.name} />
            <TextField
              label="E-posta"
              type="email"
              value={form.email}
              onChange={set('email')}
              required
              disabled={editing}
              error={Boolean(fieldErrors.email)}
              helperText={fieldErrors.email || (editing ? 'E-posta değiştirilemez.' : undefined)}
            />
            <TextField select label="Rol" value={form.role} onChange={set('role')} helperText={roleHints[form.role]}>
              {options(role).map((o) => (
                <MenuItem key={o.value} value={o.value}>
                  {o.label}
                </MenuItem>
              ))}
            </TextField>
            <TextField
              label={editing ? 'Yeni şifre (isteğe bağlı)' : 'Şifre'}
              type="password"
              autoComplete="new-password"
              value={form.password}
              onChange={set('password')}
              required={!editing}
              error={Boolean(fieldErrors.password)}
              helperText={fieldErrors.password || '8-72 karakter.'}
            />
            {editing && (
              <FormControlLabel
                control={<Switch checked={form.enabled} onChange={set('enabled')} />}
                label={form.enabled ? 'Aktif' : 'Pasif: giriş yapamaz, incident atanamaz'}
              />
            )}
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose}>Vazgeç</Button>
          <Button
            type="submit"
            variant="contained"
            disabled={mutation.isPending || !form.name.trim() || (!editing && (!form.email.trim() || !form.password))}
          >
            {editing ? 'Kaydet' : 'Ekle'}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}
