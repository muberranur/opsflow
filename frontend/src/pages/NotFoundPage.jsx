import { Link as RouterLink } from 'react-router'
import Button from '@mui/material/Button'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'

export default function NotFoundPage() {
  return (
    <Stack spacing={2} sx={{ alignItems: 'center', py: 8 }}>
      <Typography variant="h4" component="h1">
        Sayfa bulunamadı
      </Typography>
      <Typography sx={{ color: 'text.secondary' }}>Aradığınız sayfa taşınmış veya hiç var olmamış olabilir.</Typography>
      <Button component={RouterLink} to="/" variant="contained">
        Genel Bakış'a dön
      </Button>
    </Stack>
  )
}
