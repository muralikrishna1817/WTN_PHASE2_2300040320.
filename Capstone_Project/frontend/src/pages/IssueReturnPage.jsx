import { useCallback, useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { bookApi, loanApi, userApi } from '../api/endpoints';
import { extractApiError } from '../api/http';
import PaginationBar from '../components/PaginationBar';
import { EmptyState, ErrorAlert, LoadingSpinner, SuccessAlert } from '../components/StateBlocks';
import StatusBadge from '../components/StatusBadge';
import { useLiveSync } from '../context/LiveSyncContext';
import { useToast } from '../context/ToastContext';
import { getDueCountdown } from '../utils/timeUtils';

export default function IssueReturnPage() {
  const [searchParams] = useSearchParams();
  const { syncVersion, triggerRefresh } = useLiveSync();
  const { pushToast } = useToast();

  const [members, setMembers] = useState([]);
  const [books, setBooks] = useState([]);
  const [loansPage, setLoansPage] = useState(null);
  const [memberId, setMemberId] = useState('');
  const [bookId, setBookId] = useState(searchParams.get('bookId') || '');
  const [memberSearch, setMemberSearch] = useState('');
  const [bookSearch, setBookSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ACTIVE');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [issuing, setIssuing] = useState(false);
  const [actionLoanId, setActionLoanId] = useState(null);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadDropdowns = useCallback(async () => {
    const [mData, bData] = await Promise.all([
      userApi.listMembers({ active: true, page: 0, size: 100 }),
      bookApi.searchBooks({ page: 0, size: 100, sort: 'title,asc' })
    ]);
    setMembers(mData.content || []);
    setBooks(bData.content || []);
  }, []);

  const loadLoans = useCallback(async (targetPage = page, showSpinner = false) => {
    if (showSpinner) setLoading(true);
    try {
      const data = await loanApi.listLoans({
        status: statusFilter || undefined,
        page: targetPage,
        size: 10,
        sort: 'id,desc'
      });
      setLoansPage(data);
      setError('');
    } catch (err) {
      setError(extractApiError(err, 'Failed to load loans.'));
    } finally {
      setLoading(false);
    }
  }, [statusFilter, page]);

  useEffect(() => {
    loadDropdowns().catch(() => {});
  }, [loadDropdowns]);

  useEffect(() => {
    loadLoans(page, true);
  }, [page, loadLoans]);

  useEffect(() => {
    if (syncVersion > 0) {
      loadLoans(page, false);
      loadDropdowns().catch(() => {});
    }
  }, [syncVersion, page, loadLoans, loadDropdowns]);

  const filteredMembers = useMemo(() => {
    const q = memberSearch.trim().toLowerCase();
    if (!q) return members;
    return members.filter((m) =>
      m.name.toLowerCase().includes(q) || m.email.toLowerCase().includes(q)
    );
  }, [members, memberSearch]);

  const filteredBooks = useMemo(() => {
    const q = bookSearch.trim().toLowerCase();
    if (!q) return books;
    return books.filter((b) => b.title.toLowerCase().includes(q));
  }, [books, bookSearch]);

  const selectedBook = books.find((b) => String(b.id) === String(bookId));

  const handleIssue = async (e) => {
    e.preventDefault();
    if (!memberId || !bookId) {
      setError('Please select both a member and a book.');
      return;
    }
    setIssuing(true);
    setError('');
    setNotice('');
    try {
      const loan = await loanApi.issueLoan({ memberId: Number(memberId), bookId: Number(bookId) });
      const msg = `Issued "${loan.bookTitle}" to ${loan.memberName} (Loan #${loan.id}, Status: ${loan.status}).`;
      setNotice(msg);
      pushToast('Book Issued', msg, 'success');
      triggerRefresh('loan-issued');
      await Promise.all([loadLoans(0, false), loadDropdowns()]);
      setPage(0);
    } catch (err) {
      setError(extractApiError(err, 'Failed to issue loan.'));
    } finally {
      setIssuing(false);
    }
  };

  const handleReturn = async (loanId) => {
    setActionLoanId(loanId);
    setError('');
    setNotice('');
    try {
      const updated = await loanApi.returnLoan(loanId);
      const msg = `Loan #${loanId} returned (${updated.bookTitle}).`;
      setNotice(msg);
      pushToast('Book Returned', msg, 'success');
      triggerRefresh('loan-returned');
      await Promise.all([loadLoans(page, false), loadDropdowns()]);
    } catch (err) {
      setError(extractApiError(err, 'Failed to return book.'));
    } finally {
      setActionLoanId(null);
    }
  };

  const handleSimulateOverdue = async (loanId) => {
    setActionLoanId(loanId);
    setError('');
    setNotice('');
    try {
      const updated = await loanApi.simulateOverdue(loanId, 4);
      const msg = `Loan #${loanId} due date shifted back 4 days (${updated.dueDate}) for overdue testing.`;
      setNotice(msg);
      pushToast('Overdue Simulated', msg, 'warning');
      triggerRefresh('loan-overdue');
      await loadLoans(page, false);
    } catch (err) {
      setError(extractApiError(err, 'Failed to simulate overdue.'));
    } finally {
      setActionLoanId(null);
    }
  };

  return (
    <div>
      <div className="mb-3">
        <h1 className="h3 fw-bold mb-1">Issue &amp; Return Desk</h1>
        <p className="text-muted small mb-0">Live circulation workstation with member lock &amp; atomic stock holds.</p>
      </div>

      <ErrorAlert message={error} onDismiss={() => setError('')} />
      <SuccessAlert message={notice} onDismiss={() => setNotice('')} />

      <div className="row g-4">
        <div className="col-lg-4">
          <div className="lms-card p-3 p-md-4">
            <h2 className="h5 fw-bold mb-3">Issue a Book</h2>
            <form onSubmit={handleIssue}>
              <div className="mb-2">
                <input
                  type="search"
                  aria-label="Filter patron options"
                  className="form-control form-control-sm mb-1"
                  placeholder="Quick filter member..."
                  value={memberSearch}
                  onChange={(e) => setMemberSearch(e.target.value)}
                />
                <label htmlFor="issue-member" className="form-label small fw-medium">Member</label>
                <select
                  id="issue-member"
                  className="form-select"
                  value={memberId}
                  onChange={(e) => setMemberId(e.target.value)}
                  required
                >
                  <option value="">Select active member...</option>
                  {filteredMembers.map((m) => (
                    <option key={m.id} value={m.id}>{m.name} ({m.email})</option>
                  ))}
                </select>
              </div>

              <div className="mb-3 mt-3">
                <input
                  type="search"
                  aria-label="Filter title options"
                  className="form-control form-control-sm mb-1"
                  placeholder="Quick filter book..."
                  value={bookSearch}
                  onChange={(e) => setBookSearch(e.target.value)}
                />
                <label htmlFor="issue-book" className="form-label small fw-medium">Book</label>
                <select
                  id="issue-book"
                  className="form-select"
                  value={bookId}
                  onChange={(e) => setBookId(e.target.value)}
                  required
                >
                  <option value="">Select book...</option>
                  {filteredBooks.map((b) => (
                    <option key={b.id} value={b.id}>
                      {b.title} ({b.availableCopies}/{b.totalCopies} avail)
                    </option>
                  ))}
                </select>
              </div>

              {selectedBook && (
                <div className="p-2 rounded-3 bg-body-tertiary border small mb-3">
                  <div className="fw-semibold">{selectedBook.title}</div>
                  <div className={selectedBook.availableCopies > 0 ? 'text-success' : 'text-warning'}>
                    {selectedBook.availableCopies > 0
                      ? `${selectedBook.availableCopies} copies ready to hold`
                      : '0 copies in general stock (only READY reservation holders can issue)'}
                  </div>
                </div>
              )}

              <button type="submit" className="btn btn-success w-100 fw-semibold" disabled={issuing}>
                {issuing ? 'Issuing...' : 'Issue Book'}
              </button>
            </form>
          </div>
        </div>

        <div className="col-lg-8">
          <div className="lms-card p-3 p-md-4">
            <div className="d-flex flex-wrap justify-content-between align-items-center mb-3 gap-2">
              <h2 className="h5 fw-bold mb-0">Live Circulation Queue</h2>
              <div className="d-flex flex-wrap gap-1">
                {['ACTIVE', 'PENDING', 'RETURNED', ''].map((st) => (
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
            </div>

            {loading && !loansPage ? (
              <LoadingSpinner label="Loading loans..." />
            ) : !loansPage || loansPage.content.length === 0 ? (
              <EmptyState title="No loans match this filter" />
            ) : (
              <>
                <div className="table-responsive table-wrapper" tabIndex={0} role="region" aria-label="All loans table">
                  <table className="table table-hover align-middle mb-0">
                    <thead>
                      <tr>
                        <th>Loan</th>
                        <th>Member</th>
                        <th>Book</th>
                        <th>Due</th>
                        <th>Status</th>
                        <th>Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {loansPage.content.map((loan) => {
                        const cd = getDueCountdown(loan.dueDate, loan.status);
                        return (
                          <tr key={loan.id}>
                            <td>#{loan.id}</td>
                            <td>
                              <div className="fw-medium">{loan.memberName}</div>
                              <small className="text-muted">{loan.memberEmail}</small>
                            </td>
                            <td className="fw-medium">{loan.bookTitle}</td>
                            <td>
                              <div>{loan.dueDate}</div>
                              {cd && <span className={`badge bg-${cd.tone}`}>{cd.label}</span>}
                            </td>
                            <td><StatusBadge status={loan.status} /></td>
                            <td>
                              {loan.status === 'ACTIVE' ? (
                                <div className="d-flex flex-wrap gap-1">
                                  <button
                                    type="button"
                                    className="btn btn-primary btn-sm"
                                    disabled={actionLoanId === loan.id}
                                    onClick={() => handleReturn(loan.id)}
                                  >
                                    Return
                                  </button>
                                  <button
                                    type="button"
                                    className="btn btn-outline-warning btn-sm"
                                    disabled={actionLoanId === loan.id}
                                    onClick={() => handleSimulateOverdue(loan.id)}
                                  >
                                    Mark 4d Overdue
                                  </button>
                                </div>
                              ) : (
                                <span className="text-muted small">Returned {loan.returnedAt || ''}</span>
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
              </>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
