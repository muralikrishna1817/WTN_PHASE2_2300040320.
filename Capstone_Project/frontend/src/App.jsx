import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import AppShell from './components/AppShell';
import { AuthProvider } from './context/AuthContext';
import { LiveSyncProvider } from './context/LiveSyncContext';
import { ToastProvider } from './context/ToastContext';
import BookDetailPage from './pages/BookDetailPage';
import BookManagementPage from './pages/BookManagementPage';
import CataloguePage from './pages/CataloguePage';
import DashboardPage from './pages/DashboardPage';
import FinesPage from './pages/FinesPage';
import IssueReturnPage from './pages/IssueReturnPage';
import LoginPage from './pages/LoginPage';
import MemberManagementPage from './pages/MemberManagementPage';
import MyLoansPage from './pages/MyLoansPage';
import NotificationsPage from './pages/NotificationsPage';
import ProfilePage from './pages/ProfilePage';
import RegisterPage from './pages/RegisterPage';
import ReportsPage from './pages/ReportsPage';
import ReservationsPage from './pages/ReservationsPage';
import ProtectedRoute from './routes/ProtectedRoute';

export function AppRoutes() {
  return (
    <AppShell>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />

        <Route element={<ProtectedRoute />}>
          <Route path="/dashboard" element={<DashboardPage />} />
          <Route path="/books" element={<CataloguePage />} />
          <Route path="/books/:id" element={<BookDetailPage />} />
          <Route path="/reservations" element={<ReservationsPage />} />
          <Route path="/fines" element={<FinesPage />} />
          <Route path="/profile" element={<ProfilePage />} />
        </Route>

        <Route element={<ProtectedRoute allowedRoles={['MEMBER']} />}>
          <Route path="/my-loans" element={<MyLoansPage />} />
          <Route path="/notifications" element={<NotificationsPage />} />
        </Route>

        <Route element={<ProtectedRoute allowedRoles={['LIBRARIAN']} />}>
          <Route path="/issue-return" element={<IssueReturnPage />} />
        </Route>

        <Route element={<ProtectedRoute allowedRoles={['LIBRARIAN', 'ADMIN']} />}>
          <Route path="/manage/books" element={<BookManagementPage />} />
          <Route path="/manage/members" element={<MemberManagementPage />} />
          <Route path="/reports" element={<ReportsPage />} />
        </Route>

        <Route path="*" element={<Navigate to="/dashboard" replace />} />
      </Routes>
    </AppShell>
  );
}

export default function App() {
  return (
    <BrowserRouter>
      <ToastProvider>
        <AuthProvider>
          <LiveSyncProvider>
            <AppRoutes />
          </LiveSyncProvider>
        </AuthProvider>
      </ToastProvider>
    </BrowserRouter>
  );
}
