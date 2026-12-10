import Chip from '@mui/material/Chip'
import { toneStyles } from './tones'


/**
 * Durum etiketi: renkli ikon + yazı. Yazı her zaman metin renginde kalır,
 * renk yalnızca ikonda ve kenarlıkta; anlam renge bağlı değildir.
 */
export default function StatusChip({ map, value, size = 'small' }) {
  const entry = map[value] || { label: value ?? '-', tone: 'neutral' }
  const { color, Icon } = toneStyles[entry.tone] || toneStyles.neutral

  return (
    <Chip
      size={size}
      variant="outlined"
      label={entry.label}
      icon={<Icon style={{ color }} />}
      sx={{
        borderColor: color,
        bgcolor: `color-mix(in srgb, ${color} 10%, transparent)`,
        color: 'text.primary',
      }}
    />
  )
}
