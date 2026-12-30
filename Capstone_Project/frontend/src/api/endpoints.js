import http from './http';

export const authApi = {
  login: (data) => http.post('/auth/login', data).then((r) => r.data),
  register: (data) => http.post('/auth/register', data).then((r) => r.data)
};

export const userApi = {
  getMe: () => http.get('/users/me').then((r) => r.data),
  updateMe: (data) => http.put('/users/me', data).then((r) => r.data),
  listMembers: (params) => http.get('/members', { params }).then((r) => r.data),
  updateMemberStatus: (id, active) => http.patch(`/members/${id}/status`, { active }).then((r) => r.data),
  listLibrarians: (params) => http.get('/librarians', { params }).then((r) => r.data),
  createLibrarian: (data) => http.post('/librarians', data).then((r) => r.data),
  updateLibrarianStatus: (id, active) => http.patch(`/librarians/${id}/status`, { active }).then((r) => r.data)
};

export const bookApi = {
  searchBooks: (params) => http.get('/books', { params }).then((r) => r.data),
  getBook: (id) => http.get(`/books/${id}`).then((r) => r.data),
  createBook: (data) => http.post('/books', data).then((r) => r.data),
  updateBook: (id, data) => http.put(`/books/${id}`, data).then((r) => r.data),
  deleteBook: (id) => http.delete(`/books/${id}`).then((r) => r.data),
  listCategories: () => http.get('/categories').then((r) => r.data),
  createCategory: (name) => http.post('/categories', { name }).then((r) => r.data),
  listAuthors: () => http.get('/authors').then((r) => r.data),
  createAuthor: (name) => http.post('/authors', { name }).then((r) => r.data)
};

export const loanApi = {
  issueLoan: (data) => http.post('/loans', data).then((r) => r.data),
  returnLoan: (id) => http.post(`/loans/${id}/return`).then((r) => r.data),
  renewLoan: (id) => http.post(`/loans/${id}/renew`).then((r) => r.data),
  getMyLoans: (params) => http.get('/loans/my', { params }).then((r) => r.data),
  listLoans: (params) => http.get('/loans', { params }).then((r) => r.data),
  simulateOverdue: (id, daysOverdue) =>
    http.post(`/loans/${id}/simulate-overdue`, { daysOverdue }).then((r) => r.data)
};

export const reservationApi = {
  createReservation: (bookId) => http.post('/reservations', { bookId }).then((r) => r.data),
  cancelReservation: (id) => http.delete(`/reservations/${id}`).then((r) => r.data),
  getMyReservations: (params) => http.get('/reservations/my', { params }).then((r) => r.data),
  listReservations: (params) => http.get('/reservations', { params }).then((r) => r.data)
};

export const fineApi = {
  getMyFines: (params) => http.get('/fines/my', { params }).then((r) => r.data),
  getMyUnpaidTotal: () => http.get('/fines/my/unpaid-total').then((r) => r.data),
  listFines: (params) => http.get('/fines', { params }).then((r) => r.data),
  payFine: (id) => http.post(`/fines/${id}/pay`).then((r) => r.data)
};

export const notificationApi = {
  getMyNotifications: (params) => http.get('/notifications/my', { params }).then((r) => r.data),
  markAsRead: (id) => http.patch(`/notifications/${id}/read`).then((r) => r.data)
};

export const reportApi = {
  getLoanReport: () => http.get('/reports/loans').then((r) => r.data),
  getFineReport: () => http.get('/reports/fines').then((r) => r.data)
};
