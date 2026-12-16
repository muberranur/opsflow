import { lazy, Suspense } from 'react'
import { Route, Routes } from 'react-router'
import AppLayout from './layout/AppLayout'
import { RequireAdmin, RequireAuth } from './auth/RequireAuth'
import { Loading } from './components/QueryState'
import LoginPage from './pages/LoginPage'
import OverviewPage from './pages/OverviewPage'

// Diğer sayfalar ilk açıldıklarında indirilir (ilk yükleme küçük kalsın)
const ServicesPage = lazy(() => import('./pages/ServicesPage'))
const MetricsPage = lazy(() => import('./pages/MetricsPage'))
const LogsPage = lazy(() => import('./pages/LogsPage'))
const AlertsPage = lazy(() => import('./pages/AlertsPage'))
const IncidentsPage = lazy(() => import('./pages/IncidentsPage'))
const IncidentDetailPage = lazy(() => import('./pages/IncidentDetailPage'))
const ReliabilityPage = lazy(() => import('./pages/ReliabilityPage'))
const AdminPage = lazy(() => import('./pages/AdminPage'))
const NotFoundPage = lazy(() => import('./pages/NotFoundPage'))

export default function App() {
  return (
    <Suspense fallback={<Loading />}>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route element={<RequireAuth />}>
          <Route element={<AppLayout />}>
            <Route index element={<OverviewPage />} />
            <Route path="services" element={<ServicesPage />} />
            <Route path="metrics" element={<MetricsPage />} />
            <Route path="logs" element={<LogsPage />} />
            <Route path="alerts" element={<AlertsPage />} />
            <Route path="incidents" element={<IncidentsPage />} />
            <Route path="incidents/:id" element={<IncidentDetailPage />} />
            <Route path="reliability" element={<ReliabilityPage />} />
            <Route element={<RequireAdmin />}>
              <Route path="admin" element={<AdminPage />} />
            </Route>
            <Route path="*" element={<NotFoundPage />} />
          </Route>
        </Route>
      </Routes>
    </Suspense>
  )
}
