import { useState } from 'react'
import { Navigate, useLocation, useNavigate } from 'react-router'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import Divider from '@mui/material/Divider'
import LinearProgress from '@mui/material/LinearProgress'
import Link from '@mui/material/Link'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import GitHub from '@mui/icons-material/GitHub'
import PlayArrowRounded from '@mui/icons-material/PlayArrowRounded'
import { useAuth } from '../auth/AuthContext'
import { useServerStatus } from '../api/useServerStatus'

const REPO_URL = 'https://github.com/muberranur/opsflow'

function ServerStatus({ status }) {
  if (status === 'waking') {
    return (
      <Alert severity="info" icon={false}>
        <Typography variant="body2" sx={{ fontWeight: 600, mb: 0.5 }}>
          Sunucu uyanıyor...
        </Typography>
        <Typography variant="body2" sx={{ mb: 1 }}>
          Demo ücretsiz bir sunucuda çalışıyor. Bir süre kullanılmayınca uyku moduna geçer, ilk açılış yaklaşık bir
          dakika sürebilir. Sayfayı kapatmayın, hazır olunca giriş seçenekleri burada görünecek.
        </Typography>
        <LinearProgress />
      </Alert>
    )
  }
  if (status === 'unreachable') {
    return (
      <Alert severity="warning">
        Sunucuya şu anda ulaşılamıyor. Birkaç dakika sonra sayfayı yenileyip tekrar deneyin.
      </Alert>
    )
  }
  return null
}

export default function LoginPage() {
  const { login, demoLogin, isAuthenticated, expired } = useAuth()
  const server = useServerStatus()
  const navigate = useNavigate()
  const location = useLocation()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const target = location.state?.from?.pathname || '/'

  if (isAuthenticated) {
    return <Navigate to={target} replace />
  }

  async function signIn(action) {
    setBusy(true)
    setError(null)
    try {
      await action()
      navigate(target, { replace: true })
    } catch (err) {
      setError(err.status === 401 ? 'E-posta veya şifre hatalı.' : err.message)
      setBusy(false)
    }
  }

  function handleSubmit(event) {
    event.preventDefault()
    signIn(() => login(email.trim(), password))
  }

  return (
    <Box
      sx={{
        minHeight: '100vh',
        display: 'grid',
        placeItems: 'center',
        bgcolor: 'background.default',
        p: 2,
      }}
    >
      <Stack spacing={2} sx={{ width: '100%', maxWidth: 420 }}>
        <Card>
          <CardContent sx={{ p: 4 }}>
            <Stack spacing={1} sx={{ alignItems: 'center', mb: 3 }}>
              <Box component="img" src="/favicon.svg" alt="" sx={{ width: 48, height: 48 }} />
              <Typography variant="h5" component="h1">
                OpsFlow
              </Typography>
              <Typography variant="body2" sx={{ color: 'text.secondary', textAlign: 'center' }}>
                Sistem izleme, güvenilirlik ve operasyon yönetimi
              </Typography>
            </Stack>

            <Stack spacing={2}>
              {expired && !error && <Alert severity="info">Oturumunuzun süresi doldu. Lütfen tekrar giriş yapın.</Alert>}
              {error && <Alert severity="error">{error}</Alert>}
              <ServerStatus status={server.status} />

              {server.demo && (
                <>
                  <Button
                    variant="contained"
                    size="large"
                    startIcon={<PlayArrowRounded />}
                    disabled={busy}
                    onClick={() => signIn(demoLogin)}
                  >
                    Demo hesabıyla gir
                  </Button>
                  <Typography variant="caption" sx={{ color: 'text.secondary', textAlign: 'center' }}>
                    Kayıt gerekmez. Demo hesabı Operatör yetkisindedir: alarmları onaylayabilir, incident açıp
                    güncelleyebilirsiniz. Veriler örnek veridir.
                  </Typography>
                  <Divider>veya</Divider>
                </>
              )}

              <Stack component="form" spacing={2} onSubmit={handleSubmit} noValidate>
                <TextField
                  label="E-posta"
                  type="email"
                  autoComplete="username"
                  value={email}
                  onChange={(event) => setEmail(event.target.value)}
                  required
                  autoFocus={!server.demo}
                  fullWidth
                />
                <TextField
                  label="Şifre"
                  type="password"
                  autoComplete="current-password"
                  value={password}
                  onChange={(event) => setPassword(event.target.value)}
                  required
                  fullWidth
                />
                <Button
                  type="submit"
                  variant={server.demo ? 'outlined' : 'contained'}
                  size="large"
                  disabled={busy || !email || !password}
                >
                  {busy ? 'Giriş yapılıyor...' : 'Giriş yap'}
                </Button>
              </Stack>
            </Stack>
          </CardContent>
        </Card>

        <Typography variant="body2" sx={{ color: 'text.secondary', textAlign: 'center', px: 2 }}>
          Servis sağlığı, alarm, incident, post-mortem, SLO ve yedekleme takibini tek panelde toplayan açık kaynak
          bir DevOps projesi.{' '}
          <Link href={REPO_URL} target="_blank" rel="noreferrer" sx={{ display: 'inline-flex', alignItems: 'center', gap: 0.5 }}>
            <GitHub sx={{ fontSize: 16 }} />
            Kaynak kod
          </Link>
        </Typography>
      </Stack>
    </Box>
  )
}
