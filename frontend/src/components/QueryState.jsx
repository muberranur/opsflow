import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import CircularProgress from '@mui/material/CircularProgress'
import Typography from '@mui/material/Typography'

export function Loading({ label = 'Yükleniyor...' }) {
  return (
    <Box sx={{ display: 'flex', alignItems: 'center', gap: 1.5, py: 4, justifyContent: 'center' }}>
      <CircularProgress size={22} />
      <Typography variant="body2" sx={{ color: 'text.secondary' }}>
        {label}
      </Typography>
    </Box>
  )
}

// Bir bölüm yüklenemezse yalnızca o bölüm hata gösterir (NFR-03)
export function ErrorState({ error, onRetry, title = 'Veriler yüklenemedi' }) {
  return (
    <Alert
      severity="error"
      action={
        onRetry && (
          <Button color="inherit" size="small" onClick={() => onRetry()}>
            Tekrar dene
          </Button>
        )
      }
    >
      <strong>{title}.</strong> {error?.message}
    </Alert>
  )
}

export function Empty({ children }) {
  return (
    <Typography variant="body2" sx={{ color: 'text.secondary', py: 3, textAlign: 'center' }}>
      {children}
    </Typography>
  )
}
