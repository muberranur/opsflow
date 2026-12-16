import { useQuery } from '@tanstack/react-query'
import MenuItem from '@mui/material/MenuItem'
import TextField from '@mui/material/TextField'
import { usersQuery } from '../api/queries'
import { role } from '../utils/labels'

// Sorumlu seçimi: yalnızca aktif kullanıcılar (backend de bunu zorunlu kılar)
export default function AssigneeSelect({ value, onChange, label = 'Sorumlu', error, helperText, allowEmpty = true, size }) {
  const { data = [], isPending } = useQuery(usersQuery())
  const active = data.filter((user) => user.enabled)

  return (
    <TextField
      select
      size={size}
      label={label}
      value={isPending ? '' : (value ?? '')}
      onChange={(event) => onChange(event.target.value === '' ? null : Number(event.target.value))}
      error={error}
      helperText={helperText}
      disabled={isPending}
      fullWidth
    >
      {allowEmpty && (
        <MenuItem value="">
          <em>Atanmadı</em>
        </MenuItem>
      )}
      {active.map((user) => (
        <MenuItem key={user.id} value={user.id}>
          {user.name} ({role[user.role]})
        </MenuItem>
      ))}
    </TextField>
  )
}
