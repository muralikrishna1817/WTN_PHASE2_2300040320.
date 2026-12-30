const BADGE_CLASSES = {
  ACTIVE: 'bg-success-subtle text-success-emphasis border border-success-subtle',
  PENDING: 'bg-warning-subtle text-warning-emphasis border border-warning-subtle',
  RETURNED: 'bg-secondary-subtle text-secondary-emphasis border border-secondary-subtle',
  FAILED: 'bg-danger-subtle text-danger-emphasis border border-danger-subtle',
  WAITING: 'bg-info-subtle text-info-emphasis border border-info-subtle',
  READY: 'bg-success text-white',
  FULFILLED: 'bg-primary-subtle text-primary-emphasis border border-primary-subtle',
  CANCELLED: 'bg-secondary-subtle text-secondary-emphasis',
  EXPIRED: 'bg-dark text-white',
  UNPAID: 'bg-danger-subtle text-danger-emphasis border border-danger-subtle',
  PAID: 'bg-success-subtle text-success-emphasis border border-success-subtle',
  MEMBER: 'bg-info text-dark',
  LIBRARIAN: 'bg-primary',
  ADMIN: 'bg-warning text-dark'
};

export default function StatusBadge({ status }) {
  const cls = BADGE_CLASSES[status] || 'bg-secondary';
  return <span className={`badge rounded-pill ${cls}`}>{status}</span>;
}
