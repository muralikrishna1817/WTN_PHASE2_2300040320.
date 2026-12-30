import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { extractApiError } from '../api/http';
import { BookIcon } from '../components/Icons';
import { ErrorAlert } from '../components/StateBlocks';
import { useAuth } from '../context/AuthContext';

export default function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();

  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [apiError, setApiError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const validate = () => {
    const errors = {};
    if (!name.trim() || name.trim().length < 2) {
      errors.name = 'Full name must be at least 2 characters.';
    }
    if (!email.trim() || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
      errors.email = 'Please enter a valid email address.';
    }
    if (!password || password.length < 8) {
      errors.password = 'Password must be at least 8 characters.';
    }
    return errors;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    const errors = validate();
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) return;

    setSubmitting(true);
    setApiError('');
    try {
      await register({ name: name.trim(), email: email.trim(), password });
      navigate('/dashboard', { replace: true });
    } catch (err) {
      setApiError(extractApiError(err, 'Registration failed.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="lms-auth-wrapper">
      <section className="lms-auth-hero">
        <div className="d-flex align-items-center gap-2">
          <span className="lms-brand-icon"><BookIcon size={20} /></span>
          <span className="fs-5 fw-bold">City Library Management System</span>
        </div>

        <div className="my-auto py-4">
          <h1 className="display-6 fw-bold mb-3">Join the Digital Library</h1>
          <p className="text-white-50 fs-6 mb-4" style={{ maxWidth: 460 }}>
            Create your member account in seconds to search the catalogue, reserve out-of-stock books, renew active loans, and monitor notifications in real time.
          </p>
        </div>

        <div className="small text-white-50">
          Member accounts are secured with BCrypt &amp; stateless JWT authentication.
        </div>
      </section>

      <section className="lms-auth-panel">
        <div className="lms-card p-4 p-md-5 w-100" style={{ maxWidth: 460 }}>
          <h1 className="h4 fw-bold mb-1">Register Member Account</h1>
          <p className="text-muted small mb-4">Already registered? <Link to="/login">Sign in</Link></p>

          <ErrorAlert message={apiError} onDismiss={() => setApiError('')} />

          <form onSubmit={handleSubmit} noValidate>
            <div className="mb-3">
              <label htmlFor="reg-name" className="form-label fw-medium small">Full name</label>
              <input
                id="reg-name"
                name="name"
                type="text"
                className={`form-control ${fieldErrors.name ? 'is-invalid' : ''}`}
                autoComplete="name"
                value={name}
                onChange={(e) => setName(e.target.value)}
                aria-invalid={Boolean(fieldErrors.name)}
                aria-describedby={fieldErrors.name ? 'reg-name-err' : undefined}
                required
              />
              {fieldErrors.name && (
                <div id="reg-name-err" className="invalid-feedback">{fieldErrors.name}</div>
              )}
            </div>

            <div className="mb-3">
              <label htmlFor="reg-email" className="form-label fw-medium small">Email address</label>
              <input
                id="reg-email"
                name="email"
                type="email"
                className={`form-control ${fieldErrors.email ? 'is-invalid' : ''}`}
                autoComplete="username"
                autoCorrect="off"
                autoCapitalize="none"
                spellCheck={false}
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                aria-invalid={Boolean(fieldErrors.email)}
                aria-describedby={fieldErrors.email ? 'reg-email-err' : undefined}
                required
              />
              {fieldErrors.email && (
                <div id="reg-email-err" className="invalid-feedback">{fieldErrors.email}</div>
              )}
            </div>

            <div className="mb-3">
              <label htmlFor="reg-password" className="form-label fw-medium small">Password</label>
              <div className="input-group">
                <input
                  id="reg-password"
                  name="password"
                  type={showPassword ? 'text' : 'password'}
                  className={`form-control ${fieldErrors.password ? 'is-invalid' : ''}`}
                  autoComplete="new-password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  aria-invalid={Boolean(fieldErrors.password)}
                  aria-describedby="reg-pass-help"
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
              <div id="reg-pass-help" className="form-text">Minimum 8 characters.</div>
              {fieldErrors.password && (
                <div className="invalid-feedback d-block">{fieldErrors.password}</div>
              )}
            </div>

            <button type="submit" className="btn btn-primary w-100 py-2 fw-semibold" disabled={submitting}>
              {submitting ? 'Creating account...' : 'Create account'}
            </button>
          </form>
        </div>
      </section>
    </div>
  );
}
