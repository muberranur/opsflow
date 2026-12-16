import Box from '@mui/material/Box'
import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import Link from '@mui/material/Link'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import InsightsRounded from '@mui/icons-material/InsightsRounded'

const REPO_URL = 'https://github.com/muberranur/opsflow'

/**
 * Grafana'nın olmadığı ortamlarda (ör. ücretsiz canlı demo) Metrikler ve Loglar
 * ekranlarında boş iframe yerine gösterilir.
 */
export default function GrafanaUnavailable({ what }) {
  return (
    <Card>
      <CardContent sx={{ p: { xs: 3, sm: 5 } }}>
        <Stack spacing={2} sx={{ alignItems: 'center', textAlign: 'center', maxWidth: 640, mx: 'auto' }}>
          <Box sx={{ color: 'primary.main' }}>
            <InsightsRounded sx={{ fontSize: 48 }} />
          </Box>
          <Typography variant="h6" component="h2">
            {what} bu demoda kapalı
          </Typography>
          <Typography variant="body2" sx={{ color: 'text.secondary' }}>
            OpsFlow metrik ve log verisini kopyalamaz; bu ekran Prometheus, Loki ve Grafana panellerini gömer. Ücretsiz
            canlı demoda bu araçlar çalışmıyor. Tam kurulum tek komutla yerelde açılır:
          </Typography>
          <Box
            component="code"
            sx={{ px: 2, py: 1, borderRadius: 1, bgcolor: 'action.hover', fontSize: 14, fontFamily: 'monospace' }}
          >
            cd backend &amp;&amp; docker compose up -d --build
          </Box>
          <Typography variant="body2" sx={{ color: 'text.secondary' }}>
            Kurulum ve mimari:{' '}
            <Link href={REPO_URL} target="_blank" rel="noreferrer">
              GitHub deposu
            </Link>
          </Typography>
        </Stack>
      </CardContent>
    </Card>
  )
}
