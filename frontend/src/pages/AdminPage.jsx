import { useSearchParams } from 'react-router'
import Card from '@mui/material/Card'
import Tab from '@mui/material/Tab'
import Tabs from '@mui/material/Tabs'
import PageHeader from '../components/PageHeader'
import AuditTab from './admin/AuditTab'
import UsersTab from './admin/UsersTab'

export default function AdminPage() {
  const [params, setParams] = useSearchParams()
  const tab = params.get('tab') || 'users'

  return (
    <>
      <PageHeader title="Yönetim" subtitle="Kullanıcılar, roller ve audit kayıtları (FR-02, FR-13)" />
      <Card>
        <Tabs
          value={tab}
          onChange={(_, value) => setParams(value === 'users' ? {} : { tab: value }, { replace: true })}
          sx={{ borderBottom: 1, borderColor: 'divider', px: 2 }}
        >
          <Tab value="users" label="Kullanıcılar" />
          <Tab value="audit" label="Audit kayıtları" />
        </Tabs>
        {tab === 'audit' ? <AuditTab /> : <UsersTab />}
      </Card>
    </>
  )
}
