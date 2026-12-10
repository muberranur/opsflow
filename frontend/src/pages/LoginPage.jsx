import { useState } from 'react'
import { Navigate, useLocation, useNavigate } from 'react-router'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import { useAuth } from '../auth/AuthContext'

export default function LoginPage() {
  const { login, isAuthenticated, expired } = useAuth()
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

  async function handleSubmit(event) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await login(email.trim(), password)
      navigate(target, { replace: true })
    } catch (err) {
      setError(err.status === 401 ? 'E-posta veya şifre hatalı.' : err.message)
      setBusy(false)
    }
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
      <Card sx={{ width: '100%', maxWidth: 400 }}>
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

          <Stack component="form" spacing={2} onSubmit={handleSubmit} noValidate>
            {expired && !error && <Alert severity="info">Oturumunuzun süresi doldu. Lütfen tekrar giriş yapın.</Alert>}
            {error && <Alert severity="error">{error}</Alert>}
            <TextField
              label="E-posta"
              type="email"
              autoComplete="username"
              value={email}
              onChange={(event) => setEmail(event.target.value)}
              required
              autoFocus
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
            <Button type="submit" variant="contained" size="large" disabled={busy || !email || !password}>
              {busy ? 'Giriş yapılıyor...' : 'Giriş yap'}
            </Button>
          </Stack>
        </CardContent>
      </Card>
    </Box>
  )
}
