export function formatRelativeSync(date) {
  if (!date) return 'just now';
  const secs = Math.max(0, Math.floor((Date.now() - date.getTime()) / 1000));
  if (secs < 5) return 'just now';
  if (secs < 60) return `${secs}s ago`;
  const mins = Math.floor(secs / 60);
  return `${mins}m ago`;
}

export function getDueCountdown(dueDateStr, status) {
  if (!dueDateStr || status !== 'ACTIVE') return null;
  const due = new Date(`${dueDateStr}T23:59:59`);
  const diffDays = Math.ceil((due.getTime() - Date.now()) / (1000 * 60 * 60 * 24));
  if (diffDays < 0) {
    return { label: `${Math.abs(diffDays)}d overdue`, tone: 'danger' };
  }
  if (diffDays === 0) {
    return { label: 'Due today', tone: 'warning' };
  }
  if (diffDays <= 3) {
    return { label: `Due in ${diffDays}d`, tone: 'warning' };
  }
  return { label: `${diffDays}d left`, tone: 'success' };
}

export function getHoldCountdown(expiresAtStr) {
  if (!expiresAtStr) return null;
  const diffMs = new Date(expiresAtStr).getTime() - Date.now();
  if (diffMs <= 0) return 'Expired';
  const hours = Math.floor(diffMs / (1000 * 60 * 60));
  const mins = Math.floor((diffMs % (1000 * 60 * 60)) / (1000 * 60));
  return `${hours}h ${mins}m left`;
}

const BOOK_GRADIENTS = [
  'linear-gradient(90deg, #2563eb, #38bdf8)',
  'linear-gradient(90deg, #7c3aed, #c084fc)',
  'linear-gradient(90deg, #059669, #34d399)',
  'linear-gradient(90deg, #d97706, #fbbf24)',
  'linear-gradient(90deg, #db2777, #f472b6)',
  'linear-gradient(90deg, #0f766e, #2dd4bf)'
];

export function getBookBannerGradient(idOrTitle) {
  const str = String(idOrTitle || '0');
  let hash = 0;
  for (let i = 0; i < str.length; i += 1) {
    hash = (hash * 31 + str.charCodeAt(i)) % BOOK_GRADIENTS.length;
  }
  return BOOK_GRADIENTS[Math.abs(hash) % BOOK_GRADIENTS.length];
}
