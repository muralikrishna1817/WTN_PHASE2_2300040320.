export default function PaginationBar({ page, totalPages, totalElements, onPageChange }) {
  if (totalPages <= 1) return null;

  return (
    <nav aria-label="Page navigation" className="d-flex flex-wrap justify-content-between align-items-center mt-3 gap-2">
      <small className="text-muted">
        Page <strong>{page + 1}</strong> of <strong>{totalPages}</strong> ({totalElements} total)
      </small>
      <ul className="pagination pagination-sm mb-0">
        <li className={`page-item ${page === 0 ? 'disabled' : ''}`}>
          <button
            type="button"
            className="page-link"
            disabled={page === 0}
            onClick={() => onPageChange(page - 1)}
          >
            Previous
          </button>
        </li>
        <li className={`page-item ${page + 1 >= totalPages ? 'disabled' : ''}`}>
          <button
            type="button"
            className="page-link"
            disabled={page + 1 >= totalPages}
            onClick={() => onPageChange(page + 1)}
          >
            Next
          </button>
        </li>
      </ul>
    </nav>
  );
}
