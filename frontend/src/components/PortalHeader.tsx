import { NavLink, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'

export default function PortalHeader() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()

  async function handleLogout() {
    await logout()
    navigate('/login', { replace: true })
  }

  const cls = ({ isActive }: { isActive: boolean }) => (isActive ? 'active' : '')

  return (
    <header className="portal-header">
      <div className="portal-nav">
        <b>Dorm SIS</b>
        <NavLink to="/portal" end className={cls}>Overview</NavLink>
        <NavLink to="/portal/announcements" className={cls}>Announcements</NavLink>
        <NavLink to="/portal/info" className={cls}>Dorm info</NavLink>
        <NavLink to="/portal/maintenance" className={cls}>Maintenance</NavLink>
        <NavLink to="/portal/housing" className={cls}>Housing request</NavLink>
      </div>
      <span className="portal-user">
        {user?.displayName}
        <NavLink to="/account">Account</NavLink>
        <button className="small secondary" onClick={handleLogout}>Log out</button>
      </span>
    </header>
  )
}