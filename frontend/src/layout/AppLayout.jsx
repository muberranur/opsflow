import { Suspense, useState } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router'
import { useQuery } from '@tanstack/react-query'
import AppBar from '@mui/material/AppBar'
import Badge from '@mui/material/Badge'
import Box from '@mui/material/Box'
import Chip from '@mui/material/Chip'
import Divider from '@mui/material/Divider'
import Drawer from '@mui/material/Drawer'
import IconButton from '@mui/material/IconButton'
import List from '@mui/material/List'
import ListItemButton from '@mui/material/ListItemButton'
import ListItemIcon from '@mui/material/ListItemIcon'
import ListItemText from '@mui/material/ListItemText'
import ListSubheader from '@mui/material/ListSubheader'
import Menu from '@mui/material/Menu'
import MenuItem from '@mui/material/MenuItem'
import Toolbar from '@mui/material/Toolbar'
import Tooltip from '@mui/material/Tooltip'
import Typography from '@mui/material/Typography'
import { useColorScheme } from '@mui/material/styles'
import DashboardRounded from '@mui/icons-material/DashboardRounded'
import DnsRounded from '@mui/icons-material/DnsRounded'
import ShowChartRounded from '@mui/icons-material/ShowChartRounded'
import ArticleRounded from '@mui/icons-material/ArticleRounded'
import NotificationsActiveRounded from '@mui/icons-material/NotificationsActiveRounded'
import ReportProblemRounded from '@mui/icons-material/ReportProblemRounded'
import VerifiedRounded from '@mui/icons-material/VerifiedRounded'
import AdminPanelSettingsRounded from '@mui/icons-material/AdminPanelSettingsRounded'
import MenuRounded from '@mui/icons-material/MenuRounded'
import AccountCircleRounded from '@mui/icons-material/AccountCircleRounded'
import LightModeRounded from '@mui/icons-material/LightModeRounded'
import DarkModeRounded from '@mui/icons-material/DarkModeRounded'
import SettingsBrightnessRounded from '@mui/icons-material/SettingsBrightnessRounded'
import LogoutRounded from '@mui/icons-material/LogoutRounded'
import { useAuth } from '../auth/AuthContext'
import { Loading } from '../components/QueryState'
import { dashboardQuery } from '../api/queries'
import { role as roleLabels } from '../utils/labels'

const DRAWER_WIDTH = 248

const sections = [
  {
    title: 'İzleme',
    items: [
      { to: '/', label: 'Genel Bakış', icon: <DashboardRounded />, end: true },
      { to: '/services', label: 'Servisler', icon: <DnsRounded /> },
      { to: '/metrics', label: 'Metrikler', icon: <ShowChartRounded /> },
      { to: '/logs', label: 'Loglar', icon: <ArticleRounded /> },
    ],
  },
  {
    title: 'Operasyon',
    items: [
      { to: '/alerts', label: 'Alarmlar', icon: <NotificationsActiveRounded />, badge: 'alerts' },
      { to: '/incidents', label: "Incident'lar", icon: <ReportProblemRounded /> },
      { to: '/reliability', label: 'Güvenilirlik', icon: <VerifiedRounded /> },
    ],
  },
  {
    title: 'Yönetim',
    adminOnly: true,
    items: [{ to: '/admin', label: 'Yönetim', icon: <AdminPanelSettingsRounded /> }],
  },
]

function Navigation({ onNavigate }) {
  const { isAdmin } = useAuth()
  // Menüdeki aktif alarm rozeti (dashboard özeti 30 sn'de bir yenilenir)
  const { data } = useQuery(dashboardQuery())
  const activeAlerts = data?.alerts?.active ?? 0

  return (
    <Box sx={{ overflow: 'auto' }}>
      <Toolbar sx={{ gap: 1.5 }}>
        <Box component="img" src="/favicon.svg" alt="" sx={{ width: 28, height: 28 }} />
        <Typography variant="h6" component="div" sx={{ fontWeight: 700 }}>
          OpsFlow
        </Typography>
      </Toolbar>
      <Divider />
      {sections
        .filter((section) => !section.adminOnly || isAdmin)
        .map((section) => (
          <List
            key={section.title}
            dense
            subheader={<ListSubheader sx={{ bgcolor: 'transparent', lineHeight: '36px' }}>{section.title}</ListSubheader>}
          >
            {section.items.map((item) => (
              <ListItemButton
                key={item.to}
                component={NavLink}
                to={item.to}
                end={item.end}
                onClick={onNavigate}
                sx={{
                  mx: 1,
                  borderRadius: 1,
                  '&.active': {
                    bgcolor: 'action.selected',
                    '& .MuiListItemIcon-root, & .MuiListItemText-primary': { color: 'primary.main' },
                  },
                }}
              >
                <ListItemIcon sx={{ minWidth: 38 }}>
                  {item.badge === 'alerts' ? (
                    <Badge badgeContent={activeAlerts} color="error" max={99}>
                      {item.icon}
                    </Badge>
                  ) : (
                    item.icon
                  )}
                </ListItemIcon>
                <ListItemText primary={item.label} slotProps={{ primary: { sx: { fontWeight: 500 } } }} />
              </ListItemButton>
            ))}
          </List>
        ))}
    </Box>
  )
}

function ThemeToggle() {
  const { mode, setMode } = useColorScheme()
  const next = { light: 'dark', dark: 'system', system: 'light' }
  const icons = {
    light: <LightModeRounded />,
    dark: <DarkModeRounded />,
    system: <SettingsBrightnessRounded />,
  }
  const labels = { light: 'Açık tema', dark: 'Koyu tema', system: 'Sistem teması' }
  if (!mode) {
    return null
  }
  return (
    <Tooltip title={`${labels[mode]} (değiştir)`}>
      <IconButton color="inherit" onClick={() => setMode(next[mode])} aria-label="Temayı değiştir">
        {icons[mode]}
      </IconButton>
    </Tooltip>
  )
}

function UserMenu() {
  const { user, logout } = useAuth()
  const [anchor, setAnchor] = useState(null)

  return (
    <>
      <Tooltip title="Hesap">
        <IconButton color="inherit" onClick={(event) => setAnchor(event.currentTarget)} aria-label="Hesap menüsü">
          <AccountCircleRounded />
        </IconButton>
      </Tooltip>
      <Menu anchorEl={anchor} open={Boolean(anchor)} onClose={() => setAnchor(null)}>
        <Box sx={{ px: 2, py: 1 }}>
          <Typography sx={{ fontWeight: 600 }}>{user?.name}</Typography>
          <Typography variant="body2" sx={{ color: 'text.secondary' }}>
            {user?.email}
          </Typography>
          <Chip size="small" label={roleLabels[user?.role] ?? user?.role} sx={{ mt: 1 }} />
        </Box>
        <Divider />
        <MenuItem onClick={() => logout()}>
          <ListItemIcon>
            <LogoutRounded fontSize="small" />
          </ListItemIcon>
          Çıkış yap
        </MenuItem>
      </Menu>
    </>
  )
}

export default function AppLayout() {
  const [mobileOpen, setMobileOpen] = useState(false)
  const location = useLocation()

  return (
    <Box sx={{ display: 'flex', minHeight: '100vh' }}>
      <AppBar
        position="fixed"
        color="inherit"
        sx={{
          width: { md: `calc(100% - ${DRAWER_WIDTH}px)` },
          ml: { md: `${DRAWER_WIDTH}px` },
          borderBottom: 1,
          borderColor: 'divider',
        }}
      >
        <Toolbar>
          <IconButton
            color="inherit"
            edge="start"
            onClick={() => setMobileOpen(true)}
            sx={{ mr: 1, display: { md: 'none' } }}
            aria-label="Menüyü aç"
          >
            <MenuRounded />
          </IconButton>
          <Box sx={{ flexGrow: 1 }} />
          <Chip size="small" variant="outlined" label="Demo ortamı" sx={{ mr: 1 }} />
          <ThemeToggle />
          <UserMenu />
        </Toolbar>
      </AppBar>

      <Box component="nav" sx={{ width: { md: DRAWER_WIDTH }, flexShrink: { md: 0 } }}>
        <Drawer
          variant="temporary"
          open={mobileOpen}
          onClose={() => setMobileOpen(false)}
          sx={{ display: { xs: 'block', md: 'none' }, '& .MuiDrawer-paper': { width: DRAWER_WIDTH } }}
        >
          <Navigation onNavigate={() => setMobileOpen(false)} />
        </Drawer>
        <Drawer
          variant="permanent"
          open
          sx={{ display: { xs: 'none', md: 'block' }, '& .MuiDrawer-paper': { width: DRAWER_WIDTH } }}
        >
          <Navigation />
        </Drawer>
      </Box>

      <Box
        component="main"
        key={location.pathname}
        sx={{ flexGrow: 1, minWidth: 0, p: { xs: 2, sm: 3 }, width: { md: `calc(100% - ${DRAWER_WIDTH}px)` } }}
      >
        <Toolbar />
        {/* Sayfa yüklenirken menü ve üst çubuk yerinde kalır */}
        <Suspense fallback={<Loading />}>
          <Outlet />
        </Suspense>
      </Box>
    </Box>
  )
}
