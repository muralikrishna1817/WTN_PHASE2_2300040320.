import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { bookApi, reservationApi } from '../api/endpoints';
import { extractApiError } from '../api/http';
import { ErrorAlert, LoadingSpinner, SuccessAlert } from '../components/StateBlocks';
import { useAuth } from '../context/AuthContext';
import { useLiveSync } from '../context/LiveSyncContext';
import { useToast } from '../context/ToastContext';
import { getBookBannerGradient } from '../utils/timeUtils';

export default function BookDetailPage() {
  const { id } = useParams();
  const { user } = useAuth();
  const { syncVersion, triggerRefresh } = useLiveSync();
  const { pushToast } = useToast();

  const [book, setBook] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [reserving, setReserving] = useState(false);

  const loadBook = useCallback(async (showSpinner = false) => {
    if (showSpinner) setLoading(true);
    try {
      const data = await bookApi.getBook(id);
      setBook(data);
      setError('');
    } catch (err) {
      setError(extractApiError(err, 'Book not found.'));
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadBook(true);
  }, [loadBook]);

  useEffect(() => {
    if (syncVersion > 0) loadBook(false);
  }, [syncVersion, loadBook]);

  const handleReserve = async () => {
    setReserving(true);
    setError('');
    setNotice('');
    try {
      await reservationApi.createReservation(book.id);
      const msg = 'Reservation placed! You will receive a live notice once a copy is returned.';
      setNotice(msg);
      pushToast('Reservation Placed', msg, 'success');
      triggerRefresh('reservation-created');
    } catch (err) {
      setError(extractApiError(err, 'Could not place reservation.'));
    } finally {
      setReserving(false);
    }
  };

  if (loading && !book) return <LoadingSpinner label="Loading book details..." />;

  return (
    <div>
      <Link to="/books" className="btn btn-outline-secondary btn-sm mb-3">&larr; Back to Catalogue</Link>
      <ErrorAlert message={error} onDismiss={() => setError('')} />
      <SuccessAlert message={notice} onDismiss={() => setNotice('')} />

      {book && (
        <div className="lms-book-card">
          <div className="lms-book-banner" style={{ height: 12, background: getBookBannerGradient(book.category?.name || book.id) }} />
          <div className="p-4 p-md-5">
            <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-3">
              <div className="d-flex gap-2 align-items-center">
                <span className="badge bg-body-secondary text-body border px-3 py-2">{book.category?.name}</span>
                {!book.active && <span className="badge bg-secondary">Inactive</span>}
              </div>
              <span className={`badge fs-6 px-3 py-2 ${book.availableCopies > 0 ? 'bg-success' : 'bg-danger'}`}>
                {book.availableCopies} of {book.totalCopies} copies available
              </span>
            </div>

            <h1 className="h2 fw-bold mb-2">{book.title}</h1>
            <p className="text-muted mb-4">
              <strong>Authors:</strong> {book.authors?.map((a) => a.name).join(', ')} &nbsp;·&nbsp;
              <strong>ISBN:</strong> <code>{book.isbn}</code> &nbsp;·&nbsp;
              <strong>Published:</strong> {book.publishedYear || 'N/A'}
            </p>
            <p className="fs-6 mb-4" style={{ maxWidth: 720 }}>{book.description || 'No description available.'}</p>

            <div className="d-flex flex-wrap gap-2">
              {user?.role === 'MEMBER' && book.availableCopies === 0 && book.active && (
                <button type="button" className="btn btn-warning fw-semibold" disabled={reserving} onClick={handleReserve}>
                  {reserving ? 'Reserving...' : 'Reserve Book'}
                </button>
              )}
              {user?.role === 'LIBRARIAN' && book.availableCopies > 0 && book.active && (
                <Link to={`/issue-return?bookId=${book.id}`} className="btn btn-success fw-semibold">
                  Issue This Book
                </Link>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
