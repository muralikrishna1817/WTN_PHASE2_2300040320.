import { useState } from 'react';
import { userApi } from '../api/endpoints';
import { extractApiError } from '../api/http';
import { ErrorAlert, SuccessAlert } from '../components/StateBlocks';
import StatusBadge from '../components/StatusBadge';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';

export default function ProfilePage() {
  const { user, refreshProfile } = useAuth();
  const { pushToast } = useToast();
  const [name, setName] = useState(user?.name || '');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [saving, setSaving] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!name.trim() || name.trim().length < 2) {
      setError('Name must be at least 2 characters.');
      return;
    }
    if (password && password.length < 8) {
      setError('New password must be at least 8 characters.');
      return;
    }
    setSaving(true);
    setError('');
    setSuccess('');
    try {
      await userApi.updateMe({ name: name.trim(), password: password || null });
      await refreshProfile();
      setPassword('');
      setSuccess('Profile updated successfully.');
      pushToast('Profile Saved', 'Your account details were updated.', 'success');
    } catch (err) {
      setError(extractApiError(err, 'Failed to update profile.'));
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="row justify-content-center">
      <div className="col-md-8 col-lg-6">
        <div className="lms-card p-4">
          <div className="d-flex justify-content-between align-items-center mb-3">
            <h1 className="h4 fw-bold mb-0">My Profile</h1>
            <StatusBadge status={user?.role} />
          </div>
          <ErrorAlert message={error} onDismiss={() => setError('')} />
          <SuccessAlert message={success} onDismiss={() => setSuccess('')} />

          <form onSubmit={handleSubmit}>
            <div className="mb-3">
              <label htmlFor="prof-email" className="form-label small fw-medium">Email</label>
              <input id="prof-email" className="form-control" value={user?.email || ''} disabled />
            </div>
            <div className="mb-3">
              <label htmlFor="prof-name" className="form-label small fw-medium">Full name</label>
              <input id="prof-name" className="form-control" value={name} onChange={(e) => setName(e.target.value)} required />
            </div>
            <div className="mb-3">
              <label htmlFor="prof-pass" className="form-label small fw-medium">New password (optional)</label>
              <input id="prof-pass" type="password" autoComplete="new-password" className="form-control" value={password} onChange={(e) => setPassword(e.target.value)} />
            </div>
            <button type="submit" className="btn btn-primary fw-semibold" disabled={saving}>
              {saving ? 'Saving...' : 'Save changes'}
            </button>
          </form>
        </div>
      </div>
    </div>
  );
}
