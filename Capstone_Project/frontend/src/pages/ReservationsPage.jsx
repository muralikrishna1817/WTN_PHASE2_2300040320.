import { useCallback, useEffect, useState } from 'react';
import { reservationApi } from '../api/endpoints';
import { extractApiError } from '../api/http';
import PaginationBar from '../components/PaginationBar';
import { EmptyState, ErrorAlert, LoadingSpinner, SuccessAlert } from '../components/StateBlocks';
import StatusBadge from '../components/StatusBadge';
import { useAuth } from '../context/AuthContext';
import { useLiveSync } from '../context/LiveSyncContext';
import { useToast } from '../context/ToastContext';
import { getHoldCountdown } from '../utils/timeUtils';

export default function ReservationsPage() {
  const { user } = useAuth();
  const { syncVersion, triggerRefresh } = useLiveSync();
  const { pushToast } = useToast();

  const isStaff = user?.role === 'LIBRARIAN' || user?.role === 'ADMIN';
  const [resPage, setResPage] = useState(null);
  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadReservations = useCallback(async (targetPage = page, showSpinner = false) => {
    if (showSpinner) setLoading(true);
    try {
      const data = isStaff
        ? await reservationApi.listReservations({
            status: statusFilter || undefined,
            page: targetPage,
            size: 10,
            sort: 'id,desc'
          })
        : await reservationApi.getMyReservations({ page: targetPage, size: 10, sort: 'id,desc' });
      setResPage(data);
      setError('');
    } catch (err) {
      setError(extractApiError(err, 'Failed to load reservations.'));
    } finally {
      setLoading(false);
    }
  }, [isStaff, statusFilter, page]);

  useEffect(() => {
    loadReservations(page, true);
  }, [page, loadReservations]);

  useEffect(() => {
    if (syncVersion > 0) loadReservations(page, false);
  }, [syncVersion, page, loadReservations]);

  const handleCancel = async (id) => {
    setError('');
    setNotice('');
    try {
      await reservationApi.cancelReservation(id);
      setNotice('Reservation cancelled.');
      pushToast('Reservation Cancelled', `Reservation #${id} cancelled.`, 'info');
      triggerRefresh('reservation-cancelled');
      loadReservations(page, false);
    } catch (err) {
      setError(extractApiError(err, 'Failed to cancel reservation.'));
    }
  };

  if (loading && !resPage) return <LoadingSpinner label="Loading reservations..." />;

  return (
    <div>
      <div className="d-flex flex-wrap justify-content-between align-items-center mb-3 gap-2">
        <div>
          <h1 className="h3 fw-bold mb-1">{isStaff ? 'All Reservations' : 'My Reservations'}</h1>
          <p className="text-muted small mb-0">Live queue for out-of-stock books with 2-day pickup holds.</p>
        </div>
        {isStaff && (
          <div className="d-flex flex-wrap gap-1">
            {['', 'WAITING', 'READY', 'FULFILLED', 'EXPIRED'].map((st) => (
              <button
                key={st || 'ALL'}
                type="button"
                className={`btn btn-sm lms-pill-btn ${statusFilter === st ? 'btn-primary' : 'btn-outline-secondary'}`}
                onClick={() => { setStatusFilter(st); setPage(0); }}
              >
                {st || 'All'}
              </button>
            ))}
          </div>
        )}
      </div>

      <ErrorAlert message={error} onDismiss={() => setError('')} />
      <SuccessAlert message={notice} onDismiss={() => setNotice('')} />

      {!resPage || resPage.content.length === 0 ? (
        <EmptyState
          title="No reservations found"
          description="Out-of-stock books can be reserved from the Book Catalogue."
        />
      ) : (
        <div className="lms-card p-3">
          <div className="table-responsive table-wrapper" tabIndex={0} role="region" aria-label="Reservations table">
            <table className="table table-hover align-middle mb-0">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Book</th>
                  {isStaff && <th>Member</th>}
                  <th>Status</th>
                  <th>Pickup Hold</th>
                  {!isStaff && <th>Action</th>}
                </tr>
              </thead>
              <tbody>
                {resPage.content.map((r) => {
                  const holdLeft = r.status === 'READY' ? getHoldCountdown(r.expiresAt) : null;
                  return (
                    <tr key={r.id}>
                      <td>#{r.id}</td>
                      <td className="fw-semibold">{r.bookTitle}</td>
                      {isStaff && <td>{r.memberEmail}</td>}
                      <td><StatusBadge status={r.status} /></td>
                      <td>
                        {r.expiresAt ? (
                          <div>
                            <div className="small">{new Date(r.expiresAt).toLocaleString()}</div>
                            {holdLeft && <span className="badge bg-success-subtle text-success-emphasis">{holdLeft}</span>}
                          </div>
                        ) : '-'}
                      </td>
                      {!isStaff && (
                        <td>
                          {(r.status === 'WAITING' || r.status === 'READY') ? (
                            <button
                              type="button"
                              className="btn btn-outline-danger btn-sm"
                              onClick={() => handleCancel(r.id)}
                            >
                              Cancel
                            </button>
                          ) : (
                            <span className="text-muted small">-</span>
                          )}
                        </td>
                      )}
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
          <PaginationBar
            page={resPage.page}
            totalPages={resPage.totalPages}
            totalElements={resPage.totalElements}
            onPageChange={setPage}
          />
        </div>
      )}
    </div>
  );
}
