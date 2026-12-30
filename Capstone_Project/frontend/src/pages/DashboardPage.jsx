import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { fineApi, loanApi, notificationApi, reportApi, reservationApi } from '../api/endpoints';
import { extractApiError } from '../api/http';
import { BellIcon, BookIcon, ClockIcon, LayersIcon, RupeeIcon, SwapIcon } from '../components/Icons';
import { ErrorAlert, LoadingSpinner } from '../components/StateBlocks';
import StatusBadge from '../components/StatusBadge';
import { useAuth } from '../context/AuthContext';
import { useLiveSync } from '../context/LiveSyncContext';
import { getDueCountdown } from '../utils/timeUtils';

export default function DashboardPage() {
  const { user } = useAuth();
  const { syncVersion } = useLiveSync();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [data, setData] = useState(null);

  const loadDashboard = useCallback(async (isInitial = false) => {
    if (isInitial) setLoading(true);
    try {
      if (user?.role === 'MEMBER') {
        const [loans, reservations, unpaid, notifications] = await Promise.all([
          loanApi.getMyLoans({ page: 0, size: 6, sort: 'id,desc' }),
          reservationApi.getMyReservations({ page: 0, size: 5, sort: 'id,desc' }),
          fineApi.getMyUnpaidTotal(),
          notificationApi.getMyNotifications({ page: 0, size: 5, sort: 'createdAt,desc' })
        ]);
        const activeList = (loans.content || []).filter((l) => l.status === 'ACTIVE' || l.status === 'PENDING');
        const activeRes = (reservations.content || []).filter((r) => r.status === 'WAITING' || r.status === 'READY');
        const notifs = notifications.content || [];
        setData({
          activeLoansCount: activeList.length,
          activeLoans: activeList,
          activeReservations: activeRes,
          unpaidFine: Number(unpaid.unpaidTotal ?? 0),
          unreadNotifications: notifs.filter((n) => !n.read).length,
          recentNotifications: notifs
        });
      } else {
        const [loanReport, fineReport, recentLoans] = await Promise.all([
          reportApi.getLoanReport(),
          reportApi.getFineReport(),
          loanApi.listLoans({ page: 0, size: 6, sort: 'id,desc' })
        ]);
        setData({
          loanReport,
          fineReport,
          recentLoans: recentLoans?.content || []
        });
      }
      setError('');
    } catch (err) {
      setError(extractApiError(err, 'Failed to load dashboard summary.'));
    } finally {
      setLoading(false);
    }
  }, [user?.role]);

  useEffect(() => {
    loadDashboard(true);
  }, [loadDashboard]);

  useEffect(() => {
    if (syncVersion > 0) loadDashboard(false);
  }, [syncVersion, loadDashboard]);

  if (loading && !data) return <LoadingSpinner label="Loading live workspace..." />;

  const isMember = user?.role === 'MEMBER';

  return (
    <div>
      <div className="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-3">
        <div>
          <h1 className="h3 fw-bold mb-1">Welcome, {user?.name}</h1>
          <p className="text-muted small mb-0">
            Real-time overview for <StatusBadge status={user?.role} /> · {user?.email}
          </p>
        </div>
        <div className="d-flex gap-2">
          {user?.role === 'LIBRARIAN' && (
            <Link to="/issue-return" className="btn btn-success d-inline-flex align-items-center gap-2">
              <SwapIcon size={16} /> Issue / Return Desk
            </Link>
          )}
          <Link to="/books" className="btn btn-primary d-inline-flex align-items-center gap-2">
            <BookIcon size={16} /> Browse Catalogue
          </Link>
        </div>
      </div>

      <ErrorAlert message={error} onDismiss={() => setError('')} />

      {isMember && data && (
        <>
          <div className="row g-3 mb-4">
            <div className="col-sm-6 col-xl-3">
              <div className="lms-stat-card h-100">
                <div className="d-flex justify-content-between align-items-start mb-2">
                  <div>
                    <div className="text-muted small">Active Loans</div>
                    <div className="fs-3 fw-bold">{data.activeLoansCount} <span className="fs-6 text-muted fw-normal">/ 3</span></div>
                  </div>
                  <span className="lms-stat-icon bg-primary-subtle text-primary"><ClockIcon /></span>
                </div>
                <div className="progress" style={{ height: 6 }}>
                  <div
                    className={`progress-bar ${data.activeLoansCount >= 3 ? 'bg-warning' : 'bg-primary'}`}
                    style={{ width: `${Math.min(100, (data.activeLoansCount / 3) * 100)}%` }}
                  />
                </div>
                <Link to="/my-loans" className="small text-decoration-none d-inline-block mt-2">Manage loans &rarr;</Link>
              </div>
            </div>

            <div className="col-sm-6 col-xl-3">
              <div className="lms-stat-card h-100">
                <div className="d-flex justify-content-between align-items-start mb-2">
                  <div>
                    <div className="text-muted small">Reservations</div>
                    <div className="fs-3 fw-bold">{data.activeReservations.length}</div>
                  </div>
                  <span className="lms-stat-icon bg-info-subtle text-info"><LayersIcon /></span>
                </div>
                <div className="small text-muted">
                  {data.activeReservations.some((r) => r.status === 'READY')
                    ? 'A reserved book is READY for pickup!'
                    : 'Queue updates automatically'}
                </div>
                <Link to="/reservations" className="small text-decoration-none d-inline-block mt-2">View queue &rarr;</Link>
              </div>
            </div>

            <div className="col-sm-6 col-xl-3">
              <div className="lms-stat-card h-100">
                <div className="d-flex justify-content-between align-items-start mb-2">
                  <div>
                    <div className="text-muted small">Unpaid Fines</div>
                    <div className={`fs-3 fw-bold ${data.unpaidFine > 100 ? 'text-danger' : ''}`}>
                      Rs {data.unpaidFine.toFixed(2)}
                    </div>
                  </div>
                  <span className="lms-stat-icon bg-danger-subtle text-danger"><RupeeIcon /></span>
                </div>
                <div className="progress" style={{ height: 6 }}>
                  <div
                    className={`progress-bar ${data.unpaidFine > 100 ? 'bg-danger' : 'bg-success'}`}
                    style={{ width: `${Math.min(100, data.unpaidFine)}%` }}
                  />
                </div>
                <Link to="/fines" className="small text-decoration-none d-inline-block mt-2">Limit Rs 100 &rarr;</Link>
              </div>
            </div>

            <div className="col-sm-6 col-xl-3">
              <div className="lms-stat-card h-100">
                <div className="d-flex justify-content-between align-items-start mb-2">
                  <div>
                    <div className="text-muted small">Unread Notices</div>
                    <div className="fs-3 fw-bold">{data.unreadNotifications}</div>
                  </div>
                  <span className="lms-stat-icon bg-warning-subtle text-warning"><BellIcon /></span>
                </div>
                <div className="small text-muted">Live alerts on issue, return &amp; overdue</div>
                <Link to="/notifications" className="small text-decoration-none d-inline-block mt-2">Open inbox &rarr;</Link>
              </div>
            </div>
          </div>

          <div className="row g-4">
            <div className="col-lg-7">
              <div className="lms-card p-3 p-md-4 h-100">
                <div className="d-flex justify-content-between align-items-center mb-3">
                  <h2 className="h5 fw-bold mb-0">Live Loan Countdowns</h2>
                  <Link to="/my-loans" className="small text-decoration-none">All loans</Link>
                </div>
                {data.activeLoans.length === 0 ? (
                  <p className="text-muted mb-0">You have no active loans right now.</p>
                ) : (
                  <div className="list-group list-group-flush">
                    {data.activeLoans.map((loan) => {
                      const cd = getDueCountdown(loan.dueDate, loan.status);
                      return (
                        <div key={loan.id} className="list-group-item px-0 d-flex justify-content-between align-items-center gap-2">
                          <div>
                            <div className="fw-semibold">{loan.bookTitle}</div>
                            <small className="text-muted">Due {loan.dueDate} · Renewals {loan.renewCount}/1</small>
                          </div>
                          <div className="d-flex align-items-center gap-2">
                            {cd && <span className={`badge bg-${cd.tone}`}>{cd.label}</span>}
                            <StatusBadge status={loan.status} />
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>
            </div>

            <div className="col-lg-5">
              <div className="lms-card p-3 p-md-4 h-100">
                <div className="d-flex justify-content-between align-items-center mb-3">
                  <h2 className="h5 fw-bold mb-0">Recent Activity Feed</h2>
                  <Link to="/notifications" className="small text-decoration-none">View all</Link>
                </div>
                {data.recentNotifications.length === 0 ? (
                  <p className="text-muted mb-0">No notifications yet.</p>
                ) : (
                  <div className="d-flex flex-column gap-2">
                    {data.recentNotifications.map((n) => (
                      <div key={n.id} className="p-2 rounded-3 border bg-body-tertiary">
                        <div className="d-flex justify-content-between align-items-center mb-1">
                          <span className="badge bg-secondary-subtle text-secondary-emphasis">{n.type}</span>
                          {!n.read && <span className="badge bg-primary">NEW</span>}
                        </div>
                        <div className="small">{n.message}</div>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </div>
          </div>
        </>
      )}

      {!isMember && data && (
        <>
          <div className="row g-3 mb-4">
            <div className="col-sm-6 col-xl-3">
              <div className="lms-stat-card h-100">
                <div className="text-muted small">Active Loans</div>
                <div className="fs-2 fw-bold text-primary">{data.loanReport.activeLoans}</div>
                <div className="small text-muted">{data.loanReport.totalLoans} total lifetime loans</div>
              </div>
            </div>
            <div className="col-sm-6 col-xl-3">
              <div className="lms-stat-card h-100">
                <div className="text-muted small">Overdue Right Now</div>
                <div className="fs-2 fw-bold text-danger">{data.loanReport.overdueLoans}</div>
                <div className="small text-muted">Pending retry: {data.loanReport.pendingLoans}</div>
              </div>
            </div>
            <div className="col-sm-6 col-xl-3">
              <div className="lms-stat-card h-100">
                <div className="text-muted small">Active Reservations</div>
                <div className="fs-2 fw-bold text-info">{data.loanReport.activeReservations}</div>
                <Link to="/reservations" className="small text-decoration-none">Open queue &rarr;</Link>
              </div>
            </div>
            <div className="col-sm-6 col-xl-3">
              <div className="lms-stat-card h-100">
                <div className="text-muted small">Unpaid Fines</div>
                <div className="fs-2 fw-bold text-warning">Rs {Number(data.fineReport.totalUnpaidAmount).toFixed(2)}</div>
                <div className="small text-muted">Collected: Rs {Number(data.fineReport.totalCollectedAmount).toFixed(2)}</div>
              </div>
            </div>
          </div>

          <div className="row g-4">
            <div className="col-lg-8">
              <div className="lms-card p-3 p-md-4 h-100">
                <div className="d-flex justify-content-between align-items-center mb-3">
                  <h2 className="h5 fw-bold mb-0">Live Circulation Stream</h2>
                  {user?.role === 'LIBRARIAN' ? (
                    <Link to="/issue-return" className="small text-decoration-none">Open desk &rarr;</Link>
                  ) : (
                    <Link to="/reports" className="small text-decoration-none">Full reports &rarr;</Link>
                  )}
                </div>
                {data.recentLoans.length === 0 ? (
                  <p className="text-muted mb-0">No loans recorded yet.</p>
                ) : (
                  <div className="table-responsive table-wrapper">
                    <table className="table table-hover align-middle mb-0">
                      <thead>
                        <tr>
                          <th>Loan</th>
                          <th>Member</th>
                          <th>Book</th>
                          <th>Due</th>
                          <th>Status</th>
                        </tr>
                      </thead>
                      <tbody>
                        {data.recentLoans.map((l) => (
                          <tr key={l.id}>
                            <td>#{l.id}</td>
                            <td>{l.memberName}</td>
                            <td className="fw-medium">{l.bookTitle}</td>
                            <td>
                              {l.dueDate}
                              {l.overdue && <span className="badge bg-danger ms-1">OVERDUE</span>}
                            </td>
                            <td><StatusBadge status={l.status} /></td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            </div>

            <div className="col-lg-4">
              <div className="lms-card p-3 p-md-4 h-100">
                <h2 className="h5 fw-bold mb-3">Quick Actions</h2>
                <div className="d-grid gap-2">
                  {user?.role === 'LIBRARIAN' && (
                    <Link to="/issue-return" className="btn btn-success">Issue / Return Book</Link>
                  )}
                  <Link to="/manage/books" className="btn btn-outline-primary">Add / Edit Catalogue Books</Link>
                  <Link to="/manage/members" className="btn btn-outline-primary">Manage Members &amp; Staff</Link>
                  <Link to="/fines" className="btn btn-outline-primary">View &amp; Collect Fines</Link>
                  <Link to="/reports" className="btn btn-outline-secondary">Open Analytics Reports</Link>
                </div>
              </div>
            </div>
          </div>
        </>
      )}
    </div>
  );
}
