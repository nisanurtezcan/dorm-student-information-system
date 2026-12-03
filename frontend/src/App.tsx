import type { ReactNode } from 'react'
import { BrowserRouter, Navigate, NavLink, Outlet, Route, Routes, useNavigate } from 'react-router-dom'
import { AuthProvider, homeFor, useAuth } from './auth/AuthContext'
import Account from './pages/Account'
import BuildingView from './pages/BuildingView'
import Contracts from './pages/Contracts'
import Students from './pages/Students'
import Login from './pages/Login'
import SetPassword from './pages/SetPassword'
import StudentDetail from './pages/StudentDetail'
import StudentPortal from './pages/StudentPortal'
import type { Role } from './types'
import Maintenance from './pages/Maintenance'
import StudentMaintenance from './pages/StudentMaintenance'
import StudentHousing from './pages/StudentHousing'
import HousingRequests from './pages/HousingRequests'
import RoomTypes from './pages/RoomTypes'
import Announcements from './pages/Announcements'
import BeddingDates from './pages/BeddingDates'
import InfoRules from './pages/InfoRules'
import StudentAnnouncements from './pages/StudentAnnouncements'
import StudentInfo from './pages/StudentInfo'
import Statistics from './pages/Statistics'

const MANAGER: Role[] = ['MANAGER']

const menu = [
  { path: '/room-types', label: 'Room Types', element: <RoomTypes />, roles: MANAGER },
  { path: '/building-view', label: 'Building View', element: <BuildingView />, roles: MANAGER },
  { path: '/students', label: 'Students', element: <Students />, roles: MANAGER },
  { path: '/housing-requests', label: 'Housing Requests', element: <HousingRequests />, roles: MANAGER },
  { path: '/contracts', label: 'Contracts', element: <Contracts />, roles: MANAGER },
  { path: '/maintenance', label: 'Reported Maintenances', element: <Maintenance />, roles: MANAGER },
  { path: '/statistics', label: 'Statistics', element: <Statistics />, roles: MANAGER },
  { path: '/announcements', label: 'Announcements', element: <Announcements />, roles: MANAGER },
  { path: '/info', label: 'General Info & Rules', element: <InfoRules />, roles: MANAGER },
  { path: '/bedding', label: 'Bedding Dates', element: <BeddingDates />, roles: MANAGER },
]

function RequireRole({ roles, children }: { roles: Role[]; children: ReactNode }) {
  const { user, loading } = useAuth()
  if (loading) return <p style={{ padding: 24 }}>Loading...</p>
  if (!user) return <Navigate to="/login" replace />
  if (!roles.includes(user.role)) return <Navigate to={homeFor(user.role)} replace />
  return <>{children}</>
}

function HomeRedirect() {
  const { user, loading } = useAuth()
  if (loading) return <p style={{ padding: 24 }}>Loading...</p>
  return <Navigate to={user ? homeFor(user.role) : '/login'} replace />
}

function StaffLayout() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const items = menu.filter((m) => user && m.roles.includes(user.role))

  async function handleLogout() {
    await logout()
    navigate('/login', { replace: true })
  }

  return (
    <div className="layout">
      <aside className="sidebar">
        <div className="logo">Dorm Student Information System</div>
        <nav>
          {items.map((m) => (
            <NavLink key={m.path} to={m.path} className={({ isActive }) => (isActive ? 'active' : '')}>
              {m.label}
            </NavLink>
          ))}
        </nav>
        <div className="sidebar-footer">
          <div className="small">{user?.displayName}</div>
          <NavLink to="/account">Account</NavLink>
          <button className="small secondary" onClick={handleLogout}>Log out</button>
        </div>
      </aside>
      <main className="content">
        <Outlet />
      </main>
    </div>
  )
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/login" element={<Login />} />
          <Route path="/set-password" element={<SetPassword />} />
          <Route path="/" element={<HomeRedirect />} />

          <Route path="/account" element={
            <RequireRole roles={['MANAGER', 'STUDENT']}><Account /></RequireRole>
          } />

          <Route path="/portal" element={<RequireRole roles={['STUDENT']}><StudentPortal /></RequireRole>} />
          <Route path="/portal/maintenance" element={<RequireRole roles={['STUDENT']}><StudentMaintenance /></RequireRole>} />
          <Route path="/portal/housing" element={<RequireRole roles={['STUDENT']}><StudentHousing /></RequireRole>} />
          <Route path="/portal/announcements" element={<RequireRole roles={['STUDENT']}><StudentAnnouncements /></RequireRole>} />
          <Route path="/portal/info" element={<RequireRole roles={['STUDENT']}><StudentInfo /></RequireRole>} />
          <Route element={<RequireRole roles={MANAGER}><StaffLayout /></RequireRole>}>
            {menu.map((m) => (
              <Route key={m.path} path={m.path} element={<RequireRole roles={m.roles}>{m.element}</RequireRole>} />
            ))}
            <Route path="/students/:id" element={<StudentDetail />} />
          </Route>

          <Route path="*" element={<HomeRedirect />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  )
}