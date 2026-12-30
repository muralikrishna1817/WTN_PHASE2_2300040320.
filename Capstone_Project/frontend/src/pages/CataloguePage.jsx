import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { bookApi, reservationApi } from '../api/endpoints';
import { extractApiError } from '../api/http';
import PaginationBar from '../components/PaginationBar';
import { EmptyState, ErrorAlert, LoadingSpinner, SuccessAlert } from '../components/StateBlocks';
import { useAuth } from '../context/AuthContext';
import { useLiveSync } from '../context/LiveSyncContext';
import { useToast } from '../context/ToastContext';
import { getBookBannerGradient } from '../utils/timeUtils';

export default function CataloguePage() {
  const { user } = useAuth();
  const { syncVersion, triggerRefresh } = useLiveSync();
  const { pushToast } = useToast();

  const [booksPage, setBooksPage] = useState(null);
  const [categories, setCategories] = useState([]);
  const [query, setQuery] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [availableOnly, setAvailableOnly] = useState(false);
  const [sortBy, setSortBy] = useState('title,asc');
  const [viewMode, setViewMode] = useState('grid');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [reservingId, setReservingId] = useState(null);

  useEffect(() => {
    const id = setTimeout(() => {
      setDebouncedQuery(query.trim());
      setPage(0);
    }, 250);
    return () => clearTimeout(id);
  }, [query]);

  const loadBooks = useCallback(async (targetPage = page, showSpinner = true) => {
    if (showSpinner) setLoading(true);
    try {
      const data = await bookApi.searchBooks({
        q: debouncedQuery || undefined,
        categoryId: categoryId || undefined,
        availableOnly,
        page: targetPage,
        size: 9,
        sort: sortBy
      });
      setBooksPage(data);
      setError('');
    } catch (err) {
      setError(extractApiError(err, 'Could not load book catalogue.'));
    } finally {
      setLoading(false);
    }
  }, [debouncedQuery, categoryId, availableOnly, sortBy, page]);

  useEffect(() => {
    bookApi.listCategories().then(setCategories).catch(() => {});
  }, []);

  useEffect(() => {
    loadBooks(page, true);
  }, [page, loadBooks]);

  useEffect(() => {
    if (syncVersion > 0) loadBooks(page, false);
  }, [syncVersion, page, loadBooks]);

  const handleReserve = async (book) => {
    setReservingId(book.id);
    setError('');
    setNotice('');
    try {
      await reservationApi.createReservation(book.id);
      const msg = `Reserved "${book.title}". We will notify you when a copy is returned.`;
      setNotice(msg);
      pushToast('Reservation Placed', msg, 'success');
      triggerRefresh('reservation-created');
    } catch (err) {
      setError(extractApiError(err, 'Unable to reserve this book.'));
    } finally {
      setReservingId(null);
    }
  };

  return (
    <div>
      <div className="d-flex flex-wrap justify-content-between align-items-center mb-3 gap-2">
        <div>
          <h1 className="h3 fw-bold mb-0">Book Catalogue</h1>
          <p className="text-muted small mb-0">Live stock counts update automatically as books are issued or returned.</p>
        </div>
        <div className="btn-group btn-group-sm" role="group" aria-label="View mode">
          <button
            type="button"
            className={`btn ${viewMode === 'grid' ? 'btn-primary' : 'btn-outline-secondary'}`}
            onClick={() => setViewMode('grid')}
          >
            Grid
          </button>
          <button
            type="button"
            className={`btn ${viewMode === 'table' ? 'btn-primary' : 'btn-outline-secondary'}`}
            onClick={() => setViewMode('table')}
          >
            Table
          </button>
        </div>
      </div>

      <search>
        <form onSubmit={(e) => { e.preventDefault(); loadBooks(0, true); }} className="lms-card p-3 mb-3">
          <div className="row g-2 align-items-end">
            <div className="col-md-5">
              <label htmlFor="cat-search" className="form-label small fw-medium mb-1">Live Search (title, ISBN, author)</label>
              <input
                id="cat-search"
                type="search"
                className="form-control"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="Start typing e.g. Clean Code, Martin, Dune..."
              />
            </div>
            <div className="col-md-3">
              <label htmlFor="cat-sort" className="form-label small fw-medium mb-1">Sort By</label>
              <select
                id="cat-sort"
                className="form-select"
                value={sortBy}
                onChange={(e) => { setSortBy(e.target.value); setPage(0); }}
              >
                <option value="title,asc">Title (A–Z)</option>
                <option value="title,desc">Title (Z–A)</option>
                <option value="availableCopies,desc">Most Available</option>
                <option value="publishedYear,desc">Newest Published</option>
              </select>
            </div>
            <div className="col-md-2">
              <div className="form-check mb-2">
                <input
                  id="cat-avail"
                  type="checkbox"
                  className="form-check-input"
                  checked={availableOnly}
                  onChange={(e) => { setAvailableOnly(e.target.checked); setPage(0); }}
                />
                <label htmlFor="cat-avail" className="form-check-label small fw-medium">Available only</label>
              </div>
            </div>
            <div className="col-md-2">
              <button type="submit" className="btn btn-primary w-100">Search</button>
            </div>
          </div>

          <div className="d-flex flex-wrap gap-2 mt-3 pt-2 border-top">
            <button
              type="button"
              className={`btn btn-sm lms-pill-btn ${categoryId === '' ? 'btn-dark' : 'btn-outline-secondary'}`}
              onClick={() => { setCategoryId(''); setPage(0); }}
            >
              All Categories
            </button>
            {categories.map((c) => (
              <button
                key={c.id}
                type="button"
                className={`btn btn-sm lms-pill-btn ${String(categoryId) === String(c.id) ? 'btn-primary' : 'btn-outline-secondary'}`}
                onClick={() => { setCategoryId(String(c.id)); setPage(0); }}
              >
                {c.name}
              </button>
            ))}
          </div>
        </form>
      </search>

      <ErrorAlert message={error} onDismiss={() => setError('')} />
      <SuccessAlert message={notice} onDismiss={() => setNotice('')} />

      {loading && !booksPage ? (
        <LoadingSpinner label="Loading catalogue..." />
      ) : !booksPage || booksPage.content.length === 0 ? (
        <EmptyState
          title="No matching books found"
          description="Try clearing your search query or switching categories."
        />
      ) : viewMode === 'grid' ? (
        <>
          <div className="row g-3">
            {booksPage.content.map((book) => {
              const pct = book.totalCopies > 0 ? Math.round((book.availableCopies / book.totalCopies) * 100) : 0;
              return (
                <div key={book.id} className="col-md-6 col-xl-4">
                  <div className="lms-book-card h-100 d-flex flex-column">
                    <div className="lms-book-banner" style={{ background: getBookBannerGradient(book.category?.name || book.id) }} />
                    <div className="p-3 d-flex flex-column flex-grow-1">
                      <div className="d-flex justify-content-between align-items-center gap-2 mb-2">
                        <span className="badge bg-body-secondary text-body border">{book.category?.name}</span>
                        <span className={`badge ${book.availableCopies > 0 ? 'bg-success-subtle text-success-emphasis' : 'bg-danger-subtle text-danger-emphasis'}`}>
                          {book.availableCopies > 0 ? `${book.availableCopies} available` : 'Out of stock'}
                        </span>
                      </div>
                      <h2 className="h5 fw-bold mb-1">{book.title}</h2>
                      <p className="text-muted small mb-2">
                        By {book.authors?.map((a) => a.name).join(', ')} · {book.publishedYear || 'N/A'}
                      </p>
                      <p className="small text-muted flex-grow-1 mb-3">
                        {book.description || 'No description provided.'}
                      </p>

                      <div className="mb-3">
                        <div className="d-flex justify-content-between small text-muted mb-1">
                          <span>Stock</span>
                          <span>{book.availableCopies} / {book.totalCopies} copies</span>
                        </div>
                        <div className="progress" style={{ height: 6 }}>
                          <div
                            className={`progress-bar ${book.availableCopies > 0 ? 'bg-success' : 'bg-danger'}`}
                            style={{ width: `${pct}%` }}
                          />
                        </div>
                      </div>

                      <div className="d-flex justify-content-between align-items-center pt-2 border-top gap-2">
                        <Link to={`/books/${book.id}`} className="btn btn-outline-primary btn-sm">
                          Details
                        </Link>
                        {user?.role === 'MEMBER' && book.availableCopies === 0 && (
                          <button
                            type="button"
                            className="btn btn-warning btn-sm fw-medium"
                            disabled={reservingId === book.id}
                            onClick={() => handleReserve(book)}
                          >
                            {reservingId === book.id ? 'Reserving...' : 'Reserve Copy'}
                          </button>
                        )}
                        {user?.role === 'LIBRARIAN' && book.availableCopies > 0 && (
                          <Link to={`/issue-return?bookId=${book.id}`} className="btn btn-success btn-sm">
                            Issue Copy
                          </Link>
                        )}
                      </div>
                    </div>
                  </div>
                </div>
              );
            })}
          </div>
          <PaginationBar
            page={booksPage.page}
            totalPages={booksPage.totalPages}
            totalElements={booksPage.totalElements}
            onPageChange={setPage}
          />
        </>
      ) : (
        <div className="lms-card p-3">
          <div className="table-responsive table-wrapper" tabIndex={0} role="region" aria-label="Book catalogue table">
            <table className="table table-hover align-middle mb-0">
              <thead>
                <tr>
                  <th>Title</th>
                  <th>Authors</th>
                  <th>Category</th>
                  <th>ISBN</th>
                  <th>Stock</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {booksPage.content.map((book) => (
                  <tr key={book.id}>
                    <td className="fw-semibold">{book.title}</td>
                    <td className="small">{book.authors?.map((a) => a.name).join(', ')}</td>
                    <td><span className="badge bg-body-secondary text-body">{book.category?.name}</span></td>
                    <td><code>{book.isbn}</code></td>
                    <td>
                      <span className={`badge ${book.availableCopies > 0 ? 'bg-success' : 'bg-danger'}`}>
                        {book.availableCopies} / {book.totalCopies}
                      </span>
                    </td>
                    <td className="d-flex gap-1">
                      <Link to={`/books/${book.id}`} className="btn btn-outline-primary btn-sm">Details</Link>
                      {user?.role === 'MEMBER' && book.availableCopies === 0 && (
                        <button
                          type="button"
                          className="btn btn-warning btn-sm"
                          disabled={reservingId === book.id}
                          onClick={() => handleReserve(book)}
                        >
                          Reserve
                        </button>
                      )}
                      {user?.role === 'LIBRARIAN' && book.availableCopies > 0 && (
                        <Link to={`/issue-return?bookId=${book.id}`} className="btn btn-success btn-sm">Issue</Link>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <PaginationBar
            page={booksPage.page}
            totalPages={booksPage.totalPages}
            totalElements={booksPage.totalElements}
            onPageChange={setPage}
          />
        </div>
      )}
    </div>
  );
}
