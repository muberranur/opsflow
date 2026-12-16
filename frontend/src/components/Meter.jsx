import Box from '@mui/material/Box'
import Tooltip from '@mui/material/Tooltip'
import { toneStyles } from './tones'

/**
 * Bir oranı sınırına karşı gösteren ince çubuk. target verilirse hedef çizgisi çizilir.
 * Değer çubuğun yanında yazıyla da gösterilmelidir (renk tek başına anlam taşımaz).
 */
export default function Meter({ value, min = 0, max = 100, target, tone = 'info', label }) {
  const clamp = (v) => Math.min(100, Math.max(0, ((v - min) / (max - min)) * 100))
  const width = value === null || value === undefined ? 0 : clamp(value)
  const { color } = toneStyles[tone] || toneStyles.info

  return (
    <Tooltip title={label || ''} disableHoverListener={!label}>
      <Box
        role="meter"
        aria-valuenow={value ?? undefined}
        aria-valuemin={min}
        aria-valuemax={max}
        aria-label={label}
        sx={{
          position: 'relative',
          height: 8,
          borderRadius: 4,
          bgcolor: `color-mix(in srgb, ${color} 18%, transparent)`,
          // Fareyle üzerine gelmek için daha geniş alan
          '&::before': { content: '""', position: 'absolute', inset: '-6px 0' },
        }}
      >
        <Box sx={{ width: `${width}%`, height: '100%', borderRadius: 4, bgcolor: color }} />
        {target !== undefined && (
          <Box
            sx={{
              position: 'absolute',
              top: -3,
              bottom: -3,
              left: `calc(${clamp(target)}% - 1px)`,
              width: 2,
              bgcolor: 'text.primary',
            }}
          />
        )}
      </Box>
    </Tooltip>
  )
}
