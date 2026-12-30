import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { extractApiError } from '../api/http';
import { BookIcon } from '../components/Icons';
import { ErrorAlert } from '../components/StateBlocks';
import { useAuth } from '../context/AuthContext';

const DEMO_ACCOUNTS = [
  { label: 'Admin', email: 'admin@library.com', pass: 'Admin@123', badge: 'dark' },
  { label: 'Librarian', email: 'librarian@library.com', pass: 'Librarian@123', badge: 'primary' },
  { label: 'Alice (Member)', email: 'alice@library.com', pass: 'Member@123', badge: 'info' },
  { label: 'Bob (Member)', email: 'bob@library.com', pass: 'Member@123', badge: 'secondary' }
];

export default function LoginPage() {
  const { login, sessionExpired, clearSessionExpired } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const redirectTo = location.state?.from?.pathname || '/dashboard';

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [apiError, setApiError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const validate = () => {
    const errors = {};
    if (!email.trim() || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
      errors.email = 'Please enter a valid email address.';
    }
    if (!password) {
      errors.password = 'Password is required.';
    }
    return errors;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    clearSessionExpired();
    const errors = validate();
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) return;

    setSubmitting(true);
    setApiError('');
    try {
      await login({ email: email.trim(), password });
      navigate(redirectTo, { replace: true });
    } catch (err) {
      setApiError(extractApiError(err, 'Invalid email or password.'));
    } finally {
      setSubmitting(false);
    }
  };

  const fillDemo = (acc) => {
    setEmail(acc.email);
    setPassword(acc.pass);
    setFieldErrors({});
    setApiError('');
  };

  return (
    <div className="lms-auth-wrapper">
      <section className="lms-auth-hero">
        <div className="d-flex align-items-center gap-2">
          <span className="lms-brand-icon"><BookIcon size={20} /></span>
          <span className="fs-5 fw-bold">City Library Management System</span>
        </div>

        <div className="my-auto py-4">
          <span className="badge bg-white bg-opacity-10 border border-white border-opacity-25 rounded-pill px-3 py-2 mb-3">
            Real-Time Microservices Workspace
          </span>
          <h1 className="display-6 fw-bold mb-3">
            Circulation, Reservations &amp; Fines Synchronized in Real Time
          </h1>
          <p className="text-white-50 fs-6 mb-4" style={{ maxWidth: 480 }}>
            Search 20+ catalogued titles, manage instant stock holds with zero negative inventory, track due-date countdowns, and receive live overdue notifications.
          </p>
          <div className="row g-3" style={{ maxWidth: 500 }}>
            <div className="col-6">
              <div className="p-3 rounded-3 bg-white bg-opacity-10 border border-white border-opacity-10">
                <div className="fw-bold fs-5">3 Loans / 14 Days</div>
                <div className="small text-white-50">Auto-enforced member lock</div>
              </div>
            </div>
            <div className="col-6">
              <div className="p-3 rounded-3 bg-white bg-opacity-10 border border-white border-opacity-10">
                <div className="fw-bold fs-5">Live 5s Sync</div>
                <div className="small text-white-50">Cross-tab instant updates</div>
              </div>
            </div>
          </div>
        </div>

        <div className="small text-white-50">
          Powered by Spring Cloud Gateway · Eureka · OpenFeign · Resilience4j · React
        </div>
      </section>

      <section className="lms-auth-panel">
        <div className="lms-card p-4 p-md-5 w-100" style={{ maxWidth: 460 }}>
          <div className="d-flex justify-content-between align-items-center mb-3">
            <h1 className="h4 fw-bold mb-0">Sign in to Library MS</h1>
            <Link to="/register" className="small text-decoration-none fw-medium">Create account</Link>
          </div>
          <p className="text-muted small mb-4">Access your member, librarian, or admin workspace.</p>

          {sessionExpired && (
            <div className="alert alert-warning" role="alert">
              Your session has expired. Please sign in again.
            </div>
          )}
          <ErrorAlert message={apiError} onDismiss={() => setApiError('')} />

          <form onSubmit={handleSubmit} noValidate>
            <div className="mb-3">
              <label htmlFor="login-email" className="form-label fw-medium small">Email address</label>
              <input
                id="login-email"
                name="email"
                type="email"
                className={`form-control ${fieldErrors.email ? 'is-invalid' : ''}`}
                autoComplete="username"
                autoCorrect="off"
                autoCapitalize="none"
                spellCheck={false}
                value={email}
                onChange={(e) => {
                  setEmail(e.target.value);
                  if (fieldErrors.email) setFieldErrors((p) => ({ ...p, email: '' }));
                }}
                aria-invalid={Boolean(fieldErrors.email)}
                aria-describedby={fieldErrors.email ? 'login-email-err' : undefined}
                required
              />
              {fieldErrors.email && (
                <div id="login-email-err" className="invalid-feedback">{fieldErrors.email}</div>
              )}
            </div>

            <div className="mb-3">
              <label htmlFor="login-password" className="form-label fw-medium small">Password</label>
              <div className="input-group">
                <input
                  id="login-password"
                  name="password"
                  type={showPassword ? 'text' : 'password'}
                  className={`form-control ${fieldErrors.password ? 'is-invalid' : ''}`}
                  autoComplete="current-password"
                  value={password}
                  onChange={(e) => {
                    setPassword(e.target.value);
                    if (fieldErrors.password) setFieldErrors((p) => ({ ...p, password: '' }));
                  }}
                  aria-invalid={Boolean(fieldErrors.password)}
                  aria-describedby={fieldErrors.password ? 'login-password-err' : undefined}
                  required
                />
                <button
                  type="button"
                  className="btn btn-outline-secondary"
                  aria-pressed={showPassword}
                  onClick={() => setShowPassword((s) => !s)}
                >
                  {showPassword ? 'Hide' : 'Show'}
                </button>
              </div>
              {fieldErrors.password && (
                <div id="login-password-err" className="invalid-feedback d-block">{fieldErrors.password}</div>
              )}
            </div>

            <button type="submit" className="btn btn-primary w-100 py-2 fw-semibold" disabled={submitting}>
              {submitting ? 'Signing in...' : 'Sign in'}
            </button>
          </form>

          <div className="mt-4 pt-3 border-top">
            <div className="small fw-semibold text-muted mb-2">Quick-fill Demo Account:</div>
            <div className="d-flex flex-wrap gap-2">
              {DEMO_ACCOUNTS.map((acc) => (
                <button
                  key={acc.email}
                  type="button"
                  className={`btn btn-sm btn-outline-${acc.badge} lms-pill-btn`}
                  onClick={() => fillDemo(acc)}
                >
                  {acc.label}
                </button>
              ))}
            </div>
          </div>
        </div>
      </section>
    </div>
  );
}
