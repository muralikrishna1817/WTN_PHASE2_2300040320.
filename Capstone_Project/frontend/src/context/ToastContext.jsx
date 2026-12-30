import { createContext, useCallback, useContext, useState } from 'react';

const ToastContext = createContext(null);

const TONE_BORDER = {
  success: '#10b981',
  info: '#3b82f6',
  warning: '#f59e0b',
  danger: '#ef4444'
};

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([]);

  const dismissToast = useCallback((id) => {
    setToasts((prev) => prev.filter((t) => t.id !== id));
  }, []);

  const pushToast = useCallback((title, message, tone = 'info', durationMs = 5000) => {
    const id = `${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
    setToasts((prev) => [...prev.slice(-3), { id, title, message, tone }]);
    if (durationMs > 0) {
      setTimeout(() => {
        setToasts((prev) => prev.filter((t) => t.id !== id));
      }, durationMs);
    }
    return id;
  }, []);

  return (
    <ToastContext.Provider value={{ pushToast, dismissToast }}>
      {children}
      <div className="lms-toast-region" role="region" aria-label="Live notifications" aria-live="polite">
        {toasts.map((t) => (
          <div
            key={t.id}
            className="lms-toast-item"
            style={{ borderInlineStart: `4px solid ${TONE_BORDER[t.tone] || TONE_BORDER.info}` }}
          >
            <div className="flex-grow-1">
              <div className="fw-semibold small">{t.title}</div>
              {t.message && <div className="text-muted small mt-1">{t.message}</div>}
            </div>
            <button
              type="button"
              className="btn-close btn-sm"
              aria-label="Close notification"
              onClick={() => dismissToast(t.id)}
            />
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  );
}

export function useToast() {
  const ctx = useContext(ToastContext);
  if (!ctx) {
    return { pushToast: () => {}, dismissToast: () => {} };
  }
  return ctx;
}
