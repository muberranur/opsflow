import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Chip from '@mui/material/Chip'
import IconButton from '@mui/material/IconButton'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableContainer from '@mui/material/TableContainer'
import TableHead from '@mui/material/TableHead'
import TableRow from '@mui/material/TableRow'
import Tooltip from '@mui/material/Tooltip'
import AddRounded from '@mui/icons-material/AddRounded'
import EditRounded from '@mui/icons-material/EditRounded'
import { usersQuery } from '../../api/queries'
import { useAuth } from '../../auth/AuthContext'
import { ErrorState, Loading } from '../../components/QueryState'
import { role } from '../../utils/labels'
import { formatDateTime } from '../../utils/format'
import UserFormDialog from './UserFormDialog'

export default function UsersTab() {
  const { user: me } = useAuth()
  const { data, isPending, error, refetch } = useQuery(usersQuery())
  const [form, setForm] = useState(null)

  return (
    <>
      <Box sx={{ p: 2, display: 'flex', justifyContent: 'flex-end' }}>
        <Button variant="contained" startIcon={<AddRounded />} onClick={() => setForm({})}>
          Kullanıcı ekle
        </Button>
      </Box>
      {isPending ? (
        <Loading />
      ) : error ? (
        <Box sx={{ p: 2 }}>
          <ErrorState error={error} onRetry={refetch} />
        </Box>
      ) : (
        <TableContainer>
          <Table aria-label="Kullanıcılar">
            <TableHead>
              <TableRow>
                <TableCell>Ad</TableCell>
                <TableCell>E-posta</TableCell>
                <TableCell>Rol</TableCell>
                <TableCell>Durum</TableCell>
                <TableCell>Oluşturuldu</TableCell>
                <TableCell />
              </TableRow>
            </TableHead>
            <TableBody>
              {data.map((user) => (
                <TableRow key={user.id} hover>
                  <TableCell>
                    {user.name}
                    {user.id === me?.id && <Chip size="small" label="siz" sx={{ ml: 1 }} />}
                  </TableCell>
                  <TableCell>{user.email}</TableCell>
                  <TableCell>{role[user.role]}</TableCell>
                  <TableCell>{user.enabled ? 'Aktif' : 'Pasif'}</TableCell>
                  <TableCell>{formatDateTime(user.createdAt)}</TableCell>
                  <TableCell align="right">
                    <Tooltip title="Düzenle">
                      <IconButton size="small" onClick={() => setForm({ user })} aria-label={`${user.name} düzenle`}>
                        <EditRounded fontSize="small" />
                      </IconButton>
                    </Tooltip>
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      )}
      {form && <UserFormDialog user={form.user} onClose={() => setForm(null)} />}
    </>
  )
}
