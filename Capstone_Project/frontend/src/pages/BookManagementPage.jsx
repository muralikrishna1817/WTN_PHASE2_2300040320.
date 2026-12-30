import { useCallback, useEffect, useState } from 'react';
import { bookApi } from '../api/endpoints';
import { extractApiError } from '../api/http';
import PaginationBar from '../components/PaginationBar';
import { EmptyState, ErrorAlert, LoadingSpinner, SuccessAlert } from '../components/StateBlocks';
import { useLiveSync } from '../context/LiveSyncContext';
import { useToast } from '../context/ToastContext';

const INITIAL_FORM = {
  isbn: '',
  title: '',
  description: '',
  publishedYear: 2024,
  totalCopies: 3,
  categoryId: '',
  authorIds: []
};

export default function BookManagementPage() {
  const { syncVersion, triggerRefresh } = useLiveSync();
  const { pushToast } = useToast();

  const [booksPage, setBooksPage] = useState(null);
  const [categories, setCategories] = useState([]);
  const [authors, setAuthors] = useState([]);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [editingId, setEditingId] = useState(null);
  const [form, setForm] = useState(INITIAL_FORM);
  const [newCategory, setNewCategory] = useState('');
  const [newAuthor, setNewAuthor] = useState('');
  const [saving, setSaving] = useState(false);

  const loadMeta = useCallback(async () => {
    const [cats, auths] = await Promise.all([bookApi.listCategories(), bookApi.listAuthors()]);
    setCategories(cats);
    setAuthors(auths);
  }, []);

  const loadBooks = useCallback(async (targetPage = page, showSpinner = false) => {
    if (showSpinner) setLoading(true);
    try {
      const data = await bookApi.searchBooks({
        includeInactive: true,
        page: targetPage,
        size: 10,
        sort: 'id,desc'
      });
      setBooksPage(data);
      setError('');
    } catch (err) {
      setError(extractApiError(err, 'Failed to load books.'));
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadMeta().catch(() => {});
  }, [loadMeta]);

  useEffect(() => {
    loadBooks(page, true);
  }, [page, loadBooks]);

  useEffect(() => {
    if (syncVersion > 0) loadBooks(page, false);
  }, [syncVersion, page, loadBooks]);

  const handleSaveBook = async (e) => {
    e.preventDefault();
    if (!form.categoryId || form.authorIds.length === 0) {
      setError('Please select a category and at least one author.');
      return;
    }
    setSaving(true);
    setError('');
    setNotice('');
    try {
      const payload = {
        ...form,
        publishedYear: form.publishedYear ? Number(form.publishedYear) : null,
        totalCopies: Number(form.totalCopies),
        categoryId: Number(form.categoryId),
        authorIds: form.authorIds.map(Number)
      };
      if (editingId) {
        await bookApi.updateBook(editingId, payload);
        setNotice('Book updated.');
        pushToast('Book Updated', payload.title, 'success');
      } else {
        await bookApi.createBook(payload);
        setNotice('Book added to catalogue.');
        pushToast('Book Added', payload.title, 'success');
      }
      setEditingId(null);
      setForm(INITIAL_FORM);
      triggerRefresh('book-saved');
      loadBooks(page, false);
    } catch (err) {
      setError(extractApiError(err, 'Failed to save book.'));
    } finally {
      setSaving(false);
    }
  };

  const handleEdit = (b) => {
    setEditingId(b.id);
    setForm({
      isbn: b.isbn,
      title: b.title,
      description: b.description || '',
      publishedYear: b.publishedYear || 2024,
      totalCopies: b.totalCopies,
      categoryId: String(b.category?.id || ''),
      authorIds: (b.authors || []).map((a) => String(a.id))
    });
  };

  const handleSoftDelete = async (id) => {
    setError('');
    setNotice('');
    try {
      await bookApi.deleteBook(id);
      const msg = `Book #${id} deactivated (soft deleted).`;
      setNotice(msg);
      pushToast('Book Deactivated', msg, 'warning');
      triggerRefresh('book-deleted');
      loadBooks(page, false);
    } catch (err) {
      setError(extractApiError(err, 'Failed to deactivate book.'));
    }
  };

  const handleAddCategory = async (e) => {
    e.preventDefault();
    if (!newCategory.trim()) return;
    try {
      await bookApi.createCategory(newCategory.trim());
      setNewCategory('');
      await loadMeta();
      setNotice('Category added.');
    } catch (err) {
      setError(extractApiError(err, 'Failed to add category.'));
    }
  };

  const handleAddAuthor = async (e) => {
    e.preventDefault();
    if (!newAuthor.trim()) return;
    try {
      await bookApi.createAuthor(newAuthor.trim());
      setNewAuthor('');
      await loadMeta();
      setNotice('Author added.');
    } catch (err) {
      setError(extractApiError(err, 'Failed to add author.'));
    }
  };

  return (
    <div>
      <div className="mb-3">
        <h1 className="h3 fw-bold mb-1">Book Management</h1>
        <p className="text-muted small mb-0">Add titles, adjust stock safely, manage categories/authors, and soft-delete books.</p>
      </div>

      <ErrorAlert message={error} onDismiss={() => setError('')} />
      <SuccessAlert message={notice} onDismiss={() => setNotice('')} />

      <div className="row g-3 mb-4">
        <div className="col-lg-8">
          <div className="lms-card p-3 p-md-4">
            <h2 className="h5 fw-bold mb-3">{editingId ? `Edit Book #${editingId}` : 'Add New Book'}</h2>
            <form onSubmit={handleSaveBook} className="row g-2">
              <div className="col-md-4">
                <label htmlFor="bk-isbn" className="form-label small fw-medium">ISBN</label>
                <input id="bk-isbn" className="form-control" value={form.isbn} onChange={(e) => setForm({ ...form, isbn: e.target.value })} required />
              </div>
              <div className="col-md-8">
                <label htmlFor="bk-title" className="form-label small fw-medium">Title</label>
                <input id="bk-title" className="form-control" value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} required />
              </div>
              <div className="col-md-4">
                <label htmlFor="bk-cat" className="form-label small fw-medium">Category</label>
                <select id="bk-cat" className="form-select" value={form.categoryId} onChange={(e) => setForm({ ...form, categoryId: e.target.value })} required>
                  <option value="">Select category...</option>
                  {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
                </select>
              </div>
              <div className="col-md-4">
                <label htmlFor="bk-year" className="form-label small fw-medium">Published Year</label>
                <input id="bk-year" type="number" className="form-control" value={form.publishedYear} onChange={(e) => setForm({ ...form, publishedYear: e.target.value })} />
              </div>
              <div className="col-md-4">
                <label htmlFor="bk-copies" className="form-label small fw-medium">Total Copies</label>
                <input id="bk-copies" type="number" min="0" className="form-control" value={form.totalCopies} onChange={(e) => setForm({ ...form, totalCopies: e.target.value })} required />
              </div>
              <div className="col-12">
                <label htmlFor="bk-authors" className="form-label small fw-medium">Authors (Ctrl/Cmd+click for multiple)</label>
                <select
                  id="bk-authors"
                  multiple
                  className="form-select"
                  size="3"
                  value={form.authorIds}
                  onChange={(e) => setForm({ ...form, authorIds: Array.from(e.target.selectedOptions, (opt) => opt.value) })}
                  required
                >
                  {authors.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
                </select>
              </div>
              <div className="col-12">
                <label htmlFor="bk-desc" className="form-label small fw-medium">Description</label>
                <textarea id="bk-desc" rows="2" className="form-control" value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
              </div>
              <div className="col-12 d-flex gap-2 mt-2">
                <button type="submit" className="btn btn-primary" disabled={saving}>
                  {saving ? 'Saving...' : editingId ? 'Update Book' : 'Add Book'}
                </button>
                {editingId && (
                  <button type="button" className="btn btn-outline-secondary" onClick={() => { setEditingId(null); setForm(INITIAL_FORM); }}>
                    Cancel Edit
                  </button>
                )}
              </div>
            </form>
          </div>
        </div>

        <div className="col-lg-4 d-flex flex-column gap-3">
          <div className="lms-card p-3">
            <h2 className="h6 fw-bold">Quick Add Category</h2>
            <form onSubmit={handleAddCategory} className="d-flex gap-2">
              <input aria-label="New category name" className="form-control form-control-sm" value={newCategory} onChange={(e) => setNewCategory(e.target.value)} placeholder="Category name" />
              <button type="submit" className="btn btn-outline-primary btn-sm">Add</button>
            </form>
          </div>
          <div className="lms-card p-3">
            <h2 className="h6 fw-bold">Quick Add Author</h2>
            <form onSubmit={handleAddAuthor} className="d-flex gap-2">
              <input aria-label="New author name" className="form-control form-control-sm" value={newAuthor} onChange={(e) => setNewAuthor(e.target.value)} placeholder="Author name" />
              <button type="submit" className="btn btn-outline-primary btn-sm">Add</button>
            </form>
          </div>
        </div>
      </div>

      {loading && !booksPage ? (
        <LoadingSpinner label="Loading books..." />
      ) : !booksPage || booksPage.content.length === 0 ? (
        <EmptyState title="No books found" />
      ) : (
        <div className="lms-card p-3">
          <div className="table-responsive table-wrapper" tabIndex={0} role="region" aria-label="Manage books table">
            <table className="table table-hover align-middle mb-0">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Title</th>
                  <th>ISBN</th>
                  <th>Category</th>
                  <th>Stock</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {booksPage.content.map((b) => (
                  <tr key={b.id}>
                    <td>#{b.id}</td>
                    <td className="fw-semibold">{b.title}</td>
                    <td><code>{b.isbn}</code></td>
                    <td>{b.category?.name}</td>
                    <td>{b.availableCopies} / {b.totalCopies}</td>
                    <td>
                      <span className={`badge ${b.active ? 'bg-success' : 'bg-secondary'}`}>
                        {b.active ? 'ACTIVE' : 'INACTIVE'}
                      </span>
                    </td>
                    <td className="d-flex gap-1">
                      <button type="button" className="btn btn-outline-primary btn-sm" onClick={() => handleEdit(b)}>Edit</button>
                      {b.active && (
                        <button type="button" className="btn btn-outline-danger btn-sm" onClick={() => handleSoftDelete(b.id)}>Deactivate</button>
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
