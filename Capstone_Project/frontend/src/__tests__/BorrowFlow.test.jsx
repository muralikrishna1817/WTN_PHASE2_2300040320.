import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AppRoutes } from '../App';
import { AuthProvider } from '../context/AuthContext';
import { bookApi, loanApi, userApi } from '../api/endpoints';

vi.mock('../api/endpoints', async () => {
  const actual = await vi.importActual('../api/endpoints');
  return {
    ...actual,
    bookApi: {
      ...actual.bookApi,
      searchBooks: vi.fn(),
      listCategories: vi.fn()
    },
    loanApi: {
      ...actual.loanApi,
      issueLoan: vi.fn(),
      returnLoan: vi.fn(),
      renewLoan: vi.fn(),
      getMyLoans: vi.fn(),
      listLoans: vi.fn()
    },
    userApi: {
      ...actual.userApi,
      listMembers: vi.fn()
    }
  };
});

function seedAuth(user) {
  const header = btoa(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
  const payload = btoa(JSON.stringify({
    sub: user.email,
    userId: user.id,
    role: user.role,
    exp: Math.floor(Date.now() / 1000) + 3600
  }));
  localStorage.setItem('lms_auth', JSON.stringify({
    token: `${header}.${payload}.sig`,
    user
  }));
}

describe('Borrow flow', () => {
  beforeEach(() => {
    localStorage.clear();
    vi.clearAllMocks();
  });

  it('allows librarian to issue and return a book', async () => {
    const user = userEvent.setup();
    seedAuth({ id: 2, name: 'Head Librarian', email: 'librarian@library.com', role: 'LIBRARIAN', active: true });

    userApi.listMembers.mockResolvedValue({
      content: [{ id: 3, name: 'Alice Johnson', email: 'alice@library.com', role: 'MEMBER', active: true }]
    });
    bookApi.searchBooks.mockResolvedValue({
      content: [{ id: 1, title: 'Clean Code', availableCopies: 4, totalCopies: 4 }]
    });
    loanApi.listLoans
      .mockResolvedValueOnce({ content: [], page: 0, totalPages: 1, totalElements: 0 })
      .mockResolvedValueOnce({
        content: [{
          id: 10,
          memberName: 'Alice Johnson',
          memberEmail: 'alice@library.com',
          bookTitle: 'Clean Code',
          dueDate: '2027-01-06',
          status: 'ACTIVE',
          overdue: false
        }],
        page: 0,
        totalPages: 1,
        totalElements: 1
      });
    loanApi.issueLoan.mockResolvedValueOnce({
      id: 10,
      memberName: 'Alice Johnson',
      bookTitle: 'Clean Code',
      status: 'ACTIVE'
    });

    render(
      <MemoryRouter initialEntries={['/issue-return']}>
        <AuthProvider>
          <AppRoutes />
        </AuthProvider>
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByRole('option', { name: /alice johnson/i })).toBeInTheDocument();
    });

    await user.selectOptions(screen.getByLabelText(/member/i), '3');
    await user.selectOptions(screen.getByLabelText(/book/i), '1');
    await user.click(screen.getByRole('button', { name: /issue book/i }));

    await waitFor(() => {
      expect(loanApi.issueLoan).toHaveBeenCalledWith({ memberId: 3, bookId: 1 });
      expect(screen.getByText(/issued "clean code" to alice johnson/i)).toBeInTheDocument();
    });
  });

  it('allows member to view and renew an active loan', async () => {
    const user = userEvent.setup();
    seedAuth({ id: 3, name: 'Alice Johnson', email: 'alice@library.com', role: 'MEMBER', active: true });

    loanApi.getMyLoans
      .mockResolvedValueOnce({
        content: [{
          id: 10,
          bookTitle: 'Clean Code',
          issuedAt: '2026-12-23',
          dueDate: '2027-01-06',
          returnedAt: null,
          renewCount: 0,
          status: 'ACTIVE',
          overdue: false
        }],
        page: 0,
        totalPages: 1,
        totalElements: 1
      })
      .mockResolvedValueOnce({
        content: [{
          id: 10,
          bookTitle: 'Clean Code',
          issuedAt: '2026-12-23',
          dueDate: '2027-01-20',
          returnedAt: null,
          renewCount: 1,
          status: 'ACTIVE',
          overdue: false
        }],
        page: 0,
        totalPages: 1,
        totalElements: 1
      });
    loanApi.renewLoan.mockResolvedValueOnce({ id: 10, dueDate: '2027-01-20', renewCount: 1 });

    render(
      <MemoryRouter initialEntries={['/my-loans']}>
        <AuthProvider>
          <AppRoutes />
        </AuthProvider>
      </MemoryRouter>
    );

    const renewBtn = await screen.findByRole('button', { name: /renew/i });
    await user.click(renewBtn);

    await waitFor(() => {
      expect(loanApi.renewLoan).toHaveBeenCalledWith(10);
      expect(screen.getByText(/new due date: 2027-01-20/i)).toBeInTheDocument();
    });
  });
});
