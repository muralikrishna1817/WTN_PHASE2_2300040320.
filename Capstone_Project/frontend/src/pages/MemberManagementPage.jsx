import { useCallback, useEffect, useState } from 'react';
import { userApi } from '../api/endpoints';
import { extractApiError } from '../api/http';
import PaginationBar from '../components/PaginationBar';
import { EmptyState, ErrorAlert, LoadingSpinner, SuccessAlert } from '../components/StateBlocks';
import { useAuth } from '../context/AuthContext';
import { useLiveSync } from '../context/LiveSyncContext';
import { useToast } from '../context/ToastContext';

export default function MemberManagementPage() {
  const { user } = useAuth();
  const { syncVersion, triggerRefresh } = useLiveSync();
  const { pushToast } = useToast();
  const isAdmin = user?.role === 'ADMIN';

  const [membersPage, setMembersPage] = useState(null);
  const [librariansPage, setLibrariansPage] = useState(null);
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const [libName, setLibName] = useState('');
  const [libEmail, setLibEmail] = useState('');
  const [libPassword, setLibPassword] = useState('');

  const loadUsers = useCallback(async (targetPage = page, showSpinner = false) => {
    if (showSpinner) setLoading(true);
    try {
      const mData = await userApi.listMembers({ q: query.trim() || undefined, page: targetPage, size: 10 });
      setMembersPage(mData);
      if (isAdmin) {
        const lData = await userApi.listLibrarians({ page: 0, size: 20 });
        setLibrariansPage(lData);
      }
      setError('');
    } catch (err) {
      setError(extractApiError(err, 'Failed to load users.'));
    } finally {
      setLoading(false);
    }
  }, [isAdmin, query, page]);

  useEffect(() => {
    loadUsers(page, true);
  }, [page, loadUsers]);

  useEffect(() => {
    if (syncVersion > 0) loadUsers(page, false);
  }, [syncVersion, page, loadUsers]);

  const handleToggleMember = async (id, currentActive) => {
    setError('');
    setNotice('');
    try {
      await userApi.updateMemberStatus(id, !currentActive);
      const msg = `Member #${id} ${currentActive ? 'deactivated' : 'activated'}.`;
      setNotice(msg);
      pushToast('Member Status Updated', msg, 'info');
      triggerRefresh('member-status');
      loadUsers(page, false);
    } catch (err) {
      setError(extractApiError(err, 'Failed to update member status.'));
    }
  };

  const handleToggleLibrarian = async (id, currentActive) => {
    setError('');
    setNotice('');
    try {
      await userApi.updateLibrarianStatus(id, !currentActive);
      const msg = `Librarian #${id} ${currentActive ? 'deactivated' : 'activated'}.`;
      setNotice(msg);
      pushToast('Librarian Status Updated', msg, 'info');
      triggerRefresh('librarian-status');
      loadUsers(page, false);
    } catch (err) {
      setError(extractApiError(err, 'Failed to update librarian status.'));
    }
  };

  const handleCreateLibrarian = async (e) => {
    e.preventDefault();
    setError('');
    setNotice('');
    try {
      await userApi.createLibrarian({ name: libName.trim(), email: libEmail.trim(), password: libPassword });
      setLibName('');
      setLibEmail('');
      setLibPassword('');
      setNotice('Librarian account created.');
      pushToast('Librarian Created', 'New staff account is ready.', 'success');
      triggerRefresh('librarian-created');
      loadUsers(page, false);
    } catch (err) {
      setError(extractApiError(err, 'Failed to create librarian.'));
    }
  };

  return (
    <div>
      <div className="mb-3">
        <h1 className="h3 fw-bold mb-1">Users &amp; Staff</h1>
        <p className="text-muted small mb-0">Live member accounts and role-gated librarian administration.</p>
      </div>

      <ErrorAlert message={error} onDismiss={() => setError('')} />
      <SuccessAlert message={notice} onDismiss={() => setNotice('')} />

      <div className="lms-card p-3 p-md-4 mb-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center mb-3 gap-2">
          <h2 className="h5 fw-bold mb-0">Members</h2>
          <form className="d-flex gap-2" onSubmit={(e) => { e.preventDefault(); setPage(0); loadUsers(0, true); }}>
            <input aria-label="Search members" className="form-control form-control-sm" placeholder="Search name or email" value={query} onChange={(e) => setQuery(e.target.value)} />
            <button type="submit" className="btn btn-primary btn-sm">Search</button>
          </form>
        </div>

        {loading && !membersPage ? (
          <LoadingSpinner label="Loading members..." />
        ) : !membersPage || membersPage.content.length === 0 ? (
          <EmptyState title="No members found" />
        ) : (
          <>
            <div className="table-responsive table-wrapper" tabIndex={0} role="region" aria-label="Members table">
              <table className="table table-hover align-middle mb-0">
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>Name</th>
                    <th>Email</th>
                    <th>Status</th>
                    <th>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {membersPage.content.map((m) => (
                    <tr key={m.id}>
                      <td>#{m.id}</td>
                      <td className="fw-medium">{m.name}</td>
                      <td>{m.email}</td>
                      <td>
                        <span className={`badge ${m.active ? 'bg-success' : 'bg-secondary'}`}>
                          {m.active ? 'ACTIVE' : 'DISABLED'}
                        </span>
                      </td>
                      <td>
                        <button
                          type="button"
                          className={`btn btn-sm ${m.active ? 'btn-outline-danger' : 'btn-outline-success'}`}
                          onClick={() => handleToggleMember(m.id, m.active)}
                        >
                          {m.active ? 'Deactivate' : 'Activate'}
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <PaginationBar
              page={membersPage.page}
              totalPages={membersPage.totalPages}
              totalElements={membersPage.totalElements}
              onPageChange={setPage}
            />
          </>
        )}
      </div>

      {isAdmin && (
        <div className="row g-3">
          <div className="col-lg-5">
            <div className="lms-card p-3 p-md-4 h-100">
              <h2 className="h5 fw-bold mb-3">Create Librarian (Admin Only)</h2>
              <form onSubmit={handleCreateLibrarian}>
                <div className="mb-2">
                  <label htmlFor="lib-name" className="form-label small fw-medium">Name</label>
                  <input id="lib-name" className="form-control" value={libName} onChange={(e) => setLibName(e.target.value)} required />
                </div>
                <div className="mb-2">
                  <label htmlFor="lib-email" className="form-label small fw-medium">Email</label>
                  <input id="lib-email" type="email" className="form-control" value={libEmail} onChange={(e) => setLibEmail(e.target.value)} required />
                </div>
                <div className="mb-3">
                  <label htmlFor="lib-pass" className="form-label small fw-medium">Password (min 8 chars)</label>
                  <input id="lib-pass" type="password" className="form-control" value={libPassword} onChange={(e) => setLibPassword(e.target.value)} required />
                </div>
                <button type="submit" className="btn btn-primary w-100 fw-semibold">Create Librarian</button>
              </form>
            </div>
          </div>

          <div className="col-lg-7">
            <div className="lms-card p-3 p-md-4 h-100">
              <h2 className="h5 fw-bold mb-3">Librarians</h2>
              {!librariansPage || librariansPage.content.length === 0 ? (
                <EmptyState title="No librarians found" />
              ) : (
                <div className="table-responsive">
                  <table className="table table-hover align-middle mb-0">
                    <thead>
                      <tr>
                        <th>ID</th>
                        <th>Name</th>
                        <th>Email</th>
                        <th>Status</th>
                        <th>Action</th>
                      </tr>
                    </thead>
                    <tbody>
                      {librariansPage.content.map((l) => (
                        <tr key={l.id}>
                          <td>#{l.id}</td>
                          <td className="fw-medium">{l.name}</td>
                          <td>{l.email}</td>
                          <td>
                            <span className={`badge ${l.active ? 'bg-success' : 'bg-secondary'}`}>
                              {l.active ? 'ACTIVE' : 'DISABLED'}
                            </span>
                          </td>
                          <td>
                            <button
                              type="button"
                              className={`btn btn-sm ${l.active ? 'btn-outline-danger' : 'btn-outline-success'}`}
                              onClick={() => handleToggleLibrarian(l.id, l.active)}
                            >
                              {l.active ? 'Deactivate' : 'Activate'}
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
