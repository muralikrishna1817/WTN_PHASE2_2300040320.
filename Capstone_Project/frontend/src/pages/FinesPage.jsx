import { useCallback, useEffect, useState } from 'react';
import { fineApi } from '../api/endpoints';
import { extractApiError } from '../api/http';
import PaginationBar from '../components/PaginationBar';
import { EmptyState, ErrorAlert, LoadingSpinner, SuccessAlert } from '../components/StateBlocks';
import StatusBadge from '../components/StatusBadge';
import { useAuth } from '../context/AuthContext';
import { useLiveSync } from '../context/LiveSyncContext';
import { useToast } from '../context/ToastContext';

export default function FinesPage() {
  const { user } = useAuth();
  const { syncVersion, triggerRefresh } = useLiveSync();
  const { pushToast } = useToast();

  const isStaff = user?.role === 'LIBRARIAN' || user?.role === 'ADMIN';
  const [finesPage, setFinesPage] = useState(null);
  const [unpaidTotal, setUnpaidTotal] = useState(null);
  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [payingId, setPayingId] = useState(null);

  const loadFines = useCallback(async (targetPage = page, showSpinner = false) => {
    if (showSpinner) setLoading(true);
    try {
      if (isStaff) {
        const data = await fineApi.listFines({
          status: statusFilter || undefined,
          page: targetPage,
          size: 10,
          sort: 'id,desc'
        });
        setFinesPage(data);
      } else {
        const [data, summary] = await Promise.all([
          fineApi.getMyFines({ page: targetPage, size: 10, sort: 'id,desc' }),
          fineApi.getMyUnpaidTotal()
        ]);
        setFinesPage(data);
        setUnpaidTotal(summary.unpaidTotal);
      }
      setError('');
    } catch (err) {
      setError(extractApiError(err, 'Failed to load fines.'));
    } finally {
      setLoading(false);
    }
  }, [isStaff, statusFilter, page]);

  useEffect(() => {
    loadFines(page, true);
  }, [page, loadFines]);

  useEffect(() => {
    if (syncVersion > 0) loadFines(page, false);
  }, [syncVersion, page, loadFines]);

  const handlePay = async (fineId) => {
    setPayingId(fineId);
    setError('');
    setNotice('');
    try {
      const paid = await fineApi.payFine(fineId);
      const msg = `Fine #${fineId} marked PAID (Ref: ${paid.paymentReference}).`;
      setNotice(msg);
      pushToast('Payment Recorded', msg, 'success');
      triggerRefresh('fine-paid');
      loadFines(page, false);
    } catch (err) {
      setError(extractApiError(err, 'Failed to mark fine as paid.'));
    } finally {
      setPayingId(null);
    }
  };

  if (loading && !finesPage) return <LoadingSpinner label="Loading fines..." />;

  return (
    <div>
      <div className="d-flex flex-wrap justify-content-between align-items-center mb-3 gap-2">
        <div>
          <h1 className="h3 fw-bold mb-1">{isStaff ? 'Fines & Collections' : 'My Fines'}</h1>
          <p className="text-muted small mb-0">Calculated at Rs 5.00 per overdue day. Borrowing blocks above Rs 100.00.</p>
        </div>
        {isStaff && (
          <div className="d-flex gap-1">
            {['', 'UNPAID', 'PAID'].map((st) => (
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

      {!isStaff && unpaidTotal !== null && (
        <div className={`lms-card p-3 mb-3 border-start border-4 ${Number(unpaidTotal) > 100 ? 'border-danger' : 'border-primary'}`}>
          <div className="d-flex justify-content-between align-items-center mb-2">
            <span className="fw-semibold">Unpaid Balance vs Rs 100 Borrowing Limit</span>
            <strong className={Number(unpaidTotal) > 100 ? 'text-danger' : ''}>
              Rs {Number(unpaidTotal).toFixed(2)} / Rs 100.00
            </strong>
          </div>
          <div className="progress" style={{ height: 8 }}>
            <div
              className={`progress-bar ${Number(unpaidTotal) > 100 ? 'bg-danger' : 'bg-success'}`}
              style={{ width: `${Math.min(100, Number(unpaidTotal))}%` }}
            />
          </div>
        </div>
      )}

      <ErrorAlert message={error} onDismiss={() => setError('')} />
      <SuccessAlert message={notice} onDismiss={() => setNotice('')} />

      {!finesPage || finesPage.content.length === 0 ? (
        <EmptyState title="No fines recorded" description="Return books on time to keep your account clear." />
      ) : (
        <div className="lms-card p-3">
          <div className="table-responsive table-wrapper" tabIndex={0} role="region" aria-label="Fines table">
            <table className="table table-hover align-middle mb-0">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Loan</th>
                  {isStaff && <th>Member</th>}
                  <th>Book</th>
                  <th>Days Late</th>
                  <th>Amount</th>
                  <th>Status</th>
                  <th>Payment Ref</th>
                  {user?.role === 'LIBRARIAN' && <th>Action</th>}
                </tr>
              </thead>
              <tbody>
                {finesPage.content.map((f) => (
                  <tr key={f.id}>
                    <td>#{f.id}</td>
                    <td>#{f.loanId}</td>
                    {isStaff && <td>{f.memberEmail}</td>}
                    <td className="fw-medium">{f.bookTitle}</td>
                    <td>{f.overdueDays}</td>
                    <td className="fw-bold">Rs {Number(f.amount).toFixed(2)}</td>
                    <td><StatusBadge status={f.status} /></td>
                    <td><code>{f.paymentReference || '-'}</code></td>
                    {user?.role === 'LIBRARIAN' && (
                      <td>
                        {f.status === 'UNPAID' ? (
                          <button
                            type="button"
                            className="btn btn-success btn-sm"
                            disabled={payingId === f.id}
                            onClick={() => handlePay(f.id)}
                          >
                            {payingId === f.id ? 'Processing...' : 'Mark Paid'}
                          </button>
                        ) : (
                          <span className="text-muted small">Paid</span>
                        )}
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <PaginationBar
            page={finesPage.page}
            totalPages={finesPage.totalPages}
            totalElements={finesPage.totalElements}
            onPageChange={setPage}
          />
        </div>
      )}
    </div>
  );
}
