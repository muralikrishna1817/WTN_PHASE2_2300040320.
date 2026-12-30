import { useCallback, useEffect, useState } from 'react';
import { notificationApi } from '../api/endpoints';
import { extractApiError } from '../api/http';
import PaginationBar from '../components/PaginationBar';
import { EmptyState, ErrorAlert, LoadingSpinner } from '../components/StateBlocks';
import { useLiveSync } from '../context/LiveSyncContext';

export default function NotificationsPage() {
  const { syncVersion, triggerRefresh } = useLiveSync();
  const [notifPage, setNotifPage] = useState(null);
  const [unreadOnly, setUnreadOnly] = useState(false);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [markingAll, setMarkingAll] = useState(false);

  const loadNotifications = useCallback(async (targetPage = page, showSpinner = false) => {
    if (showSpinner) setLoading(true);
    try {
      const data = await notificationApi.getMyNotifications({
        page: targetPage,
        size: 10,
        sort: 'createdAt,desc'
      });
      setNotifPage(data);
      setError('');
    } catch (err) {
      setError(extractApiError(err, 'Failed to load notifications.'));
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadNotifications(page, true);
  }, [page, loadNotifications]);

  useEffect(() => {
    if (syncVersion > 0) loadNotifications(page, false);
  }, [syncVersion, page, loadNotifications]);

  const handleMarkRead = async (id) => {
    try {
      await notificationApi.markAsRead(id);
      triggerRefresh('notification-read');
      loadNotifications(page, false);
    } catch (err) {
      setError(extractApiError(err, 'Could not mark notification as read.'));
    }
  };

  const handleMarkAllRead = async () => {
    const unread = (notifPage?.content || []).filter((n) => !n.read);
    if (unread.length === 0) return;
    setMarkingAll(true);
    try {
      await Promise.all(unread.map((n) => notificationApi.markAsRead(n.id)));
      triggerRefresh('notifications-all-read');
      loadNotifications(page, false);
    } catch (err) {
      setError(extractApiError(err, 'Could not mark all notifications as read.'));
    } finally {
      setMarkingAll(false);
    }
  };

  if (loading && !notifPage) return <LoadingSpinner label="Loading notifications..." />;

  const visibleItems = (notifPage?.content || []).filter((n) => !unreadOnly || !n.read);
  const hasUnread = (notifPage?.content || []).some((n) => !n.read);

  return (
    <div>
      <div className="d-flex flex-wrap justify-content-between align-items-center mb-3 gap-2">
        <div>
          <h1 className="h3 fw-bold mb-1">Live Notifications</h1>
          <p className="text-muted small mb-0">Instant alerts for issued loans, overdue reminders, and reservation pickups.</p>
        </div>
        <div className="d-flex gap-2">
          <button
            type="button"
            className={`btn btn-sm lms-pill-btn ${unreadOnly ? 'btn-primary' : 'btn-outline-secondary'}`}
            onClick={() => setUnreadOnly((u) => !u)}
          >
            {unreadOnly ? 'Showing Unread' : 'Filter Unread'}
          </button>
          {hasUnread && (
            <button
              type="button"
              className="btn btn-sm btn-outline-primary"
              disabled={markingAll}
              onClick={handleMarkAllRead}
            >
              {markingAll ? 'Marking...' : 'Mark All Read'}
            </button>
          )}
        </div>
      </div>

      <ErrorAlert message={error} onDismiss={() => setError('')} />

      {visibleItems.length === 0 ? (
        <EmptyState title="All caught up!" description="Loan, due-date, and reservation notices appear here in real time." />
      ) : (
        <div className="lms-card p-3">
          <div className="list-group list-group-flush">
            {visibleItems.map((n) => (
              <div
                key={n.id}
                className={`list-group-item px-2 d-flex flex-wrap justify-content-between align-items-center gap-2 ${
                  n.read ? '' : 'border-start border-4 border-primary bg-body-tertiary rounded-2 my-1'
                }`}
              >
                <div>
                  <div className="d-flex align-items-center gap-2 mb-1">
                    <span className={`badge ${n.type === 'OVERDUE' ? 'bg-danger' : 'bg-secondary'}`}>{n.type}</span>
                    {!n.read && <span className="badge bg-primary">NEW</span>}
                    <small className="text-muted">{new Date(n.createdAt).toLocaleString()}</small>
                  </div>
                  <div className={n.read ? 'text-muted' : 'fw-semibold'}>{n.message}</div>
                </div>
                {!n.read && (
                  <button
                    type="button"
                    className="btn btn-outline-primary btn-sm"
                    onClick={() => handleMarkRead(n.id)}
                  >
                    Mark as read
                  </button>
                )}
              </div>
            ))}
          </div>
          <PaginationBar
            page={notifPage.page}
            totalPages={notifPage.totalPages}
            totalElements={notifPage.totalElements}
            onPageChange={setPage}
          />
        </div>
      )}
    </div>
  );
}
