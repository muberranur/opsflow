import Card from '@mui/material/Card'
import CardActionArea from '@mui/material/CardActionArea'
import CardContent from '@mui/material/CardContent'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { Link as RouterLink } from 'react-router'
import { toneStyles } from './tones'

/**
 * Tek bir güncel değer: etiket, büyük sayı, açıklama. Ton verilirse sol kenar
 * ve ikon durum rengini alır (sayı metin renginde kalır).
 */
export default function StatTile({ label, value, hint, tone, to }) {
  const style = tone ? toneStyles[tone] : null
  const content = (
    <CardContent>
      <Stack direction="row" spacing={1} sx={{ alignItems: 'center', mb: 0.5 }}>
        {style && <style.Icon fontSize="small" style={{ color: style.color }} />}
        <Typography variant="body2" sx={{ color: 'text.secondary' }}>
          {label}
        </Typography>
      </Stack>
      <Typography sx={{ fontSize: '2rem', fontWeight: 600, lineHeight: 1.2 }}>{value}</Typography>
      {hint && (
        <Typography variant="caption" sx={{ color: 'text.secondary' }}>
          {hint}
        </Typography>
      )}
    </CardContent>
  )

  return (
    <Card
      sx={{
        height: '100%',
        borderLeft: 4,
        borderLeftColor: style ? style.color : 'divider',
      }}
    >
      {to ? (
        <CardActionArea component={RouterLink} to={to} sx={{ height: '100%' }}>
          {content}
        </CardActionArea>
      ) : (
        content
      )}
    </Card>
  )
}
