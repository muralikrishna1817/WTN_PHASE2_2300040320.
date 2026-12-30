import { useEffect, useState } from 'react';
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useLiveSync } from '../context/LiveSyncContext';
import { formatRelativeSync } from '../utils/timeUtils';
import {
  BellIcon,
  BookIcon,
  ChartIcon,
  ClockIcon,
  DashboardIcon,
  LayersIcon,
  MenuIcon,
  RefreshIcon,
  RupeeIcon,
  SunMoonIcon,
  SwapIcon,
  UsersIcon
} from './Icons';
import StatusBadge from './StatusBadge';

const ROUTE_TITLES = {
  '/dashboard': 'Dashboard',
  '/books': 'Book Catalogue',
  '/my-loans': 'My Loans',
  '/reservations': 'Reservations',
  '/fines': 'Fines & Payments',
  '/notifications': 'Notifications',
  '/issue-return': 'Circulation Desk',
  '/manage/books': 'Manage Books',
  '/manage/members': 'User Management',
  '/reports': 'Analytics & Reports',
  '/profile': 'My Profile'
};

export default function AppShell({ children }) {
  const { user, isAuthenticated, logout } = useAuth();
  const { autoSync, setAutoSync, lastSyncedAt, unreadCount, overdueCount, syncing, triggerRefresh } = useLiveSync();
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [theme, setTheme] = useState(() => localStorage.getItem('lms_theme') || 'light');
  const [, setTick] = useState(0);
  const location = useLocation();
  const navigate = useNavigate();

  useEffect(() => {
    document.documentElement.setAttribute('data-bs-theme', theme);
    localStorage.setItem('lms_theme', theme);
  }, [theme]);

  useEffect(() => {
    const id = setInterval(() => setTick((t) => t + 1), 1000);
    return () => clearInterval(id);
  }, []);

  useEffect(() => {
    setDrawerOpen(false);
  }, [location.pathname]);

  if (!isAuthenticated) {
    return <main>{children}</main>;
  }

  const role = user?.role;
  const isStaff = role === 'LIBRARIAN' || role === 'ADMIN';
  const isMember = role === 'MEMBER';

  const pageTitle = ROUTE_TITLES[location.pathname]
    || (location.pathname.startsWith('/books/') ? 'Book Details' : 'Library Workspace');

  const initials = (user?.name || 'U')
    .split(' ')
    .map((p) => p[0])
    .join('')
    .slice(0, 2)
    .toUpperCase();

  const handleLogout = () => {
    logout(false);
    navigate('/login');
  };

  return (
    <div className="lms-shell">
      <div
        className={`lms-backdrop ${drawerOpen ? 'open' : ''}`}
        onClick={() => setDrawerOpen(false)}
        aria-hidden="true"
      />

      <aside className={`lms-sidebar ${drawerOpen ? 'open' : ''}`} aria-label="Primary navigation">
        <Link to="/dashboard" className="lms-brand">
          <span className="lms-brand-icon">
            <BookIcon size={18} />
          </span>
          <div>
            <div>City Library</div>
            <div style={{ fontSize: '0.7rem', color: '#94a3b8', fontWeight: 500 }}>Real-Time Portal</div>
          </div>
        </Link>

        <nav aria-label="Main">
          <ul className="lms-nav-list">
            <li>
              <NavLink className="lms-nav-link" to="/dashboard">
                <DashboardIcon /> Dashboard
              </NavLink>
            </li>
            <li>
              <NavLink className="lms-nav-link" to="/books">
                <BookIcon /> Book Catalogue
              </NavLink>
            </li>

            {isMember && (
              <>
                <li>
                  <NavLink className="lms-nav-link" to="/my-loans">
                    <ClockIcon /> My Loans
                  </NavLink>
                </li>
                <li>
                  <NavLink className="lms-nav-link" to="/reservations">
                    <LayersIcon /> Reservations
                  </NavLink>
                </li>
                <li>
                  <NavLink className="lms-nav-link" to="/fines">
                    <RupeeIcon /> My Fines
                  </NavLink>
                </li>
                <li>
                  <NavLink className="lms-nav-link justify-content-between" to="/notifications">
                    <span className="d-flex align-items-center gap-2">
                      <BellIcon /> Notifications
                    </span>
                    {unreadCount > 0 && <span className="badge rounded-pill bg-primary">{unreadCount}</span>}
                  </NavLink>
                </li>
              </>
            )}

            {role === 'LIBRARIAN' && (
              <li>
                <NavLink className="lms-nav-link justify-content-between" to="/issue-return">
                  <span className="d-flex align-items-center gap-2">
                    <SwapIcon /> Issue / Return
                  </span>
                  {overdueCount > 0 && <span className="badge rounded-pill bg-danger">{overdueCount}</span>}
                </NavLink>
              </li>
            )}

            {isStaff && (
              <>
                <li>
                  <NavLink className="lms-nav-link" to="/manage/books">
                    <BookIcon /> Manage Books
                  </NavLink>
                </li>
                <li>
                  <NavLink className="lms-nav-link" to="/manage/members">
                    <UsersIcon /> Users &amp; Staff
                  </NavLink>
                </li>
                <li>
                  <NavLink className="lms-nav-link" to="/reservations">
                    <LayersIcon /> Reservations
                  </NavLink>
                </li>
                <li>
                  <NavLink className="lms-nav-link" to="/fines">
                    <RupeeIcon /> Fines
                  </NavLink>
                </li>
                <li>
                  <NavLink className="lms-nav-link" to="/reports">
                    <ChartIcon /> Reports
                  </NavLink>
                </li>
              </>
            )}
          </ul>
        </nav>

        <div className="pt-3 mt-3 border-top border-secondary border-opacity-25">
          <Link to="/profile" className="d-flex align-items-center gap-2 text-decoration-none text-white mb-2 px-1">
            <span
              className="rounded-circle bg-primary text-white d-inline-grid fw-bold"
              style={{ width: 34, height: 34, placeItems: 'center', fontSize: '0.78rem' }}
            >
              {initials}
            </span>
            <div className="overflow-hidden">
              <div className="small fw-semibold text-truncate">{user?.name}</div>
              <StatusBadge status={role} />
            </div>
          </Link>
          <button type="button" className="btn btn-outline-light btn-sm w-100 mt-1" onClick={handleLogout}>
            Logout
          </button>
        </div>
      </aside>

      <div className="lms-main-col">
        <header className="lms-topbar">
          <div className="d-flex align-items-center gap-2">
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm d-lg-none"
              aria-label="Toggle navigation menu"
              aria-expanded={drawerOpen}
              onClick={() => setDrawerOpen((o) => !o)}
            >
              <MenuIcon />
            </button>
            <span className="fw-semibold fs-6">{pageTitle}</span>
          </div>

          <div className="d-flex align-items-center gap-2 flex-wrap">
            <button
              type="button"
              className="lms-live-pill border-1"
              title="Toggle 5-second real-time auto-sync"
              onClick={() => setAutoSync((s) => !s)}
            >
              <span className={`lms-pulse-dot ${autoSync ? '' : 'paused'}`} />
              <span>{autoSync ? 'Live' : 'Paused'}</span>
              <span className="text-muted fw-normal d-none d-sm-inline">
                · {syncing ? 'syncing...' : formatRelativeSync(lastSyncedAt)}
              </span>
            </button>

            <button
              type="button"
              className="btn btn-outline-secondary btn-sm d-inline-flex align-items-center gap-1"
              title="Sync now"
              onClick={() => triggerRefresh('manual')}
            >
              <RefreshIcon />
              <span className="d-none d-md-inline">Sync</span>
            </button>

            {isMember && (
              <Link
                to="/notifications"
                className="btn btn-outline-secondary btn-sm position-relative"
                aria-label={`Notifications (${unreadCount} unread)`}
              >
                <BellIcon size={16} />
                {unreadCount > 0 && (
                  <span className="position-absolute top-0 start-100 translate-middle badge rounded-pill bg-danger">
                    {unreadCount}
                  </span>
                )}
              </Link>
            )}

            <button
              type="button"
              className="btn btn-outline-secondary btn-sm"
              aria-label={`Switch to ${theme === 'light' ? 'dark' : 'light'} theme`}
              onClick={() => setTheme((t) => (t === 'light' ? 'dark' : 'light'))}
            >
              <SunMoonIcon />
            </button>
          </div>
        </header>

        <main className="lms-content">{children}</main>
      </div>
    </div>
  );
}
