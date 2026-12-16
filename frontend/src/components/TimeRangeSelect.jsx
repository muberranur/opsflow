import ToggleButton from '@mui/material/ToggleButton'
import ToggleButtonGroup from '@mui/material/ToggleButtonGroup'

const timeRanges = [
  { value: 'now-15m', label: '15 dk' },
  { value: 'now-1h', label: '1 saat' },
  { value: 'now-6h', label: '6 saat' },
  { value: 'now-24h', label: '24 saat' },
  { value: 'now-7d', label: '7 gün' },
]

export default function TimeRangeSelect({ value, onChange }) {
  return (
    <ToggleButtonGroup size="small" exclusive value={value} onChange={(_, next) => next && onChange(next)} aria-label="Zaman aralığı">
      {timeRanges.map((range) => (
        <ToggleButton key={range.value} value={range.value}>
          {range.label}
        </ToggleButton>
      ))}
    </ToggleButtonGroup>
  )
}
