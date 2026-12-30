import { useCallback, useEffect, useState } from 'react';
import { loanApi } from '../api/endpoints';
import { extractApiError } from '../api/http';
import PaginationBar from '../components/PaginationBar';
import { EmptyState, ErrorAlert, LoadingSpinner, SuccessAlert } from '../components/StateBlocks';
import StatusBadge from '../components/StatusBadge';
import { useLiveSync } from '../context/LiveSyncContext';
import { useToast } from '../context/ToastContext';
import { getDueCountdown } from '../utils/timeUtils';

export default function MyLoansPage() {
  const { syncVersion, triggerRefresh } = useLiveSync();
  const { pushToast } = useToast();

  const [loansPage, setLoansPage] = useState(null);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [renewingId, setRenewingId] = useState(null);

  const loadLoans = useCallback(async (targetPage = page, showSpinner = false) => {
    if (showSpinner) setLoading(true);
    try {
      const data = await loanApi.getMyLoans({ page: targetPage, size: 10, sort: 'id,desc' });
      setLoansPage(data);
      setError('');
    } catch (err) {
      setError(extractApiError(err, 'Failed to load loans.'));
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadLoans(page, true);
  }, [page, loadLoans]);

  useEffect(() => {
    if (syncVersion > 0) loadLoans(page, false);
  }, [syncVersion, page, loadLoans]);

  const handleRenew = async (loanId) => {
    setRenewingId(loanId);
    setError('');
    setNotice('');
    try {
      const updated = await loanApi.renewLoan(loanId);
      const msg = `Loan renewed! New due date: ${updated.dueDate}.`;
      setNotice(msg);
      pushToast('Loan Renewed', msg, 'success');
      triggerRefresh('loan-renewed');
      loadLoans(page, false);
    } catch (err) {
      setError(extractApiError(err, 'Could not renew loan.'));
    } finally {
      setRenewingId(null);
    }
  };

  if (loading && !loansPage) return <LoadingSpinner label="Loading your loans..." />;

  return (
    <div>
      <div className="mb-3">
        <h1 className="h3 fw-bold mb-1">My Loans</h1>
        <p className="text-muted small mb-0">Live due-date countdowns and one-click renewals (+14 days).</p>
      </div>

      <ErrorAlert message={error} onDismiss={() => setError('')} />
      <SuccessAlert message={notice} onDismiss={() => setNotice('')} />

      {!loansPage || loansPage.content.length === 0 ? (
        <EmptyState
          title="No loans yet"
          description="Ask a librarian at the desk to issue any available book from the catalogue."
        />
      ) : (
        <div className="lms-card p-3">
          <div className="table-responsive table-wrapper" tabIndex={0} role="region" aria-label="My loans table">
            <table className="table table-hover align-middle mb-0">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Book</th>
                  <th>Issued</th>
                  <th>Due Date</th>
                  <th>Returned</th>
                  <th>Renewals</th>
                  <th>Status</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {loansPage.content.map((loan) => {
                  const cd = getDueCountdown(loan.dueDate, loan.status);
                  return (
                    <tr key={loan.id}>
                      <td>#{loan.id}</td>
                      <td className="fw-semibold">{loan.bookTitle}</td>
                      <td>{loan.issuedAt}</td>
                      <td>
                        <div>{loan.dueDate}</div>
                        {cd && <span className={`badge bg-${cd.tone}`}>{cd.label}</span>}
                      </td>
                      <td>{loan.returnedAt || '-'}</td>
                      <td>{loan.renewCount} / 1</td>
                      <td><StatusBadge status={loan.status} /></td>
                      <td>
                        {loan.status === 'ACTIVE' && loan.renewCount < 1 && !loan.overdue ? (
                          <button
                            type="button"
                            className="btn btn-outline-primary btn-sm"
                            disabled={renewingId === loan.id}
                            onClick={() => handleRenew(loan.id)}
                          >
                            {renewingId === loan.id ? 'Renewing...' : 'Renew (+14d)'}
                          </button>
                        ) : (
                          <span className="text-muted small">
                            {loan.status !== 'ACTIVE' ? '-' : loan.overdue ? 'Overdue' : 'Max renewed'}
                          </span>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
          <PaginationBar
            page={loansPage.page}
            totalPages={loansPage.totalPages}
            totalElements={loansPage.totalElements}
            onPageChange={setPage}
          />
        </div>
      )}
    </div>
  );
}
