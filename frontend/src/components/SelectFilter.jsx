import MenuItem from '@mui/material/MenuItem'
import TextField from '@mui/material/TextField'

// Listelerin üstündeki filtre: "Tümü" + seçenekler
export default function SelectFilter({ label, value, onChange, options, allLabel = 'Tümü', minWidth = 160 }) {
  return (
    <TextField
      select
      size="small"
      label={label}
      value={value ?? ''}
      onChange={(event) => onChange(event.target.value || undefined)}
      sx={{ minWidth }}
    >
      <MenuItem value="">{allLabel}</MenuItem>
      {options.map((option) => (
        <MenuItem key={option.value} value={option.value}>
          {option.label}
        </MenuItem>
      ))}
    </TextField>
  )
}
