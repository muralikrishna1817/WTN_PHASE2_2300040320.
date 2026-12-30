import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AppRoutes } from '../App';
import { AuthProvider } from '../context/AuthContext';
import { authApi, fineApi, loanApi, notificationApi, reservationApi } from '../api/endpoints';

vi.mock('../api/endpoints', async () => {
  const actual = await vi.importActual('../api/endpoints');
  return {
    ...actual,
    authApi: {
      login: vi.fn(),
      register: vi.fn()
    },
    loanApi: {
      ...actual.loanApi,
      getMyLoans: vi.fn()
    },
    reservationApi: {
      ...actual.reservationApi,
      getMyReservations: vi.fn()
    },
    fineApi: {
      ...actual.fineApi,
      getMyUnpaidTotal: vi.fn()
    },
    notificationApi: {
      ...actual.notificationApi,
      getMyNotifications: vi.fn()
    }
  };
});

function createFakeJwt(payloadObj) {
  const header = btoa(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
  const payload = btoa(JSON.stringify(payloadObj));
  return `${header}.${payload}.sig`;
}

describe('Login flow', () => {
  beforeEach(() => {
    localStorage.clear();
    vi.clearAllMocks();
  });

  it('validates invalid email before calling API and logs in successfully', async () => {
    const user = userEvent.setup();

    render(
      <MemoryRouter initialEntries={['/login']}>
        <AuthProvider>
          <AppRoutes />
        </AuthProvider>
      </MemoryRouter>
    );

    // Submitting empty form shows validation message
    await user.click(screen.getByRole('button', { name: /sign in/i }));
    expect(await screen.findByText(/please enter a valid email address/i)).toBeInTheDocument();
    expect(authApi.login).not.toHaveBeenCalled();

    const token = createFakeJwt({
      sub: 'alice@library.com',
      userId: 3,
      role: 'MEMBER',
      exp: Math.floor(Date.now() / 1000) + 3600
    });

    authApi.login.mockResolvedValueOnce({
      token,
      user: { id: 3, name: 'Alice Johnson', email: 'alice@library.com', role: 'MEMBER', active: true }
    });
    loanApi.getMyLoans.mockResolvedValueOnce({ content: [], totalElements: 0 });
    reservationApi.getMyReservations.mockResolvedValueOnce({ content: [], totalElements: 0 });
    fineApi.getMyUnpaidTotal.mockResolvedValueOnce({ memberId: 3, unpaidTotal: 0 });
    notificationApi.getMyNotifications.mockResolvedValueOnce({ content: [], totalElements: 0 });

    await user.type(screen.getByLabelText(/email address/i), 'alice@library.com');
    await user.type(screen.getByLabelText(/^password$/i), 'Member@123');
    await user.click(screen.getByRole('button', { name: /sign in/i }));

    await waitFor(() => {
      expect(screen.getByText(/welcome, alice johnson/i)).toBeInTheDocument();
    });
    expect(authApi.login).toHaveBeenCalledWith({ email: 'alice@library.com', password: 'Member@123' });
  });

  it('quick-fill demo button populates email and password', async () => {
    const user = userEvent.setup();
    render(
      <MemoryRouter initialEntries={['/login']}>
        <AuthProvider>
          <AppRoutes />
        </AuthProvider>
      </MemoryRouter>
    );

    await user.click(screen.getByRole('button', { name: /librarian/i }));
    expect(screen.getByLabelText(/email address/i)).toHaveValue('librarian@library.com');
    expect(screen.getByLabelText(/^password$/i)).toHaveValue('Librarian@123');
  });
});
