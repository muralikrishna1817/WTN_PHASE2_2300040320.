import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { authApi, userApi } from '../api/endpoints';
import { getStoredAuth, setStoredAuth } from '../api/http';

const AuthContext = createContext(null);

export function decodeJwtExpiryMs(token) {
  try {
    const parts = token.split('.');
    if (parts.length !== 3) return null;
    const payload = JSON.parse(atob(parts[1].replace(/-/g, '+').replace(/_/g, '/')));
    return typeof payload.exp === 'number' ? payload.exp * 1000 : null;
  } catch {
    return null;
  }
}

export function isJwtExpired(token) {
  const expMs = decodeJwtExpiryMs(token);
  return expMs !== null && Date.now() >= expMs;
}

export function AuthProvider({ children }) {
  const [auth, setAuth] = useState(() => {
    const stored = getStoredAuth();
    if (!stored?.token || isJwtExpired(stored.token)) {
      setStoredAuth(null);
      return null;
    }
    return stored;
  });
  const [sessionExpired, setSessionExpired] = useState(false);

  const logout = useCallback((expired = false) => {
    setStoredAuth(null);
    setAuth(null);
    setSessionExpired(expired);
  }, []);

  useEffect(() => {
    const handleExpired = () => logout(true);
    window.addEventListener('lms:auth-expired', handleExpired);
    return () => window.removeEventListener('lms:auth-expired', handleExpired);
  }, [logout]);

  useEffect(() => {
    if (!auth?.token) return;
    const expMs = decodeJwtExpiryMs(auth.token);
    if (!expMs) return;
    const remaining = expMs - Date.now();
    if (remaining <= 0) {
      logout(true);
      return;
    }
    const timer = setTimeout(() => logout(true), remaining);
    return () => clearTimeout(timer);
  }, [auth?.token, logout]);

  const login = async (credentials) => {
    const res = await authApi.login(credentials);
    const nextAuth = { token: res.token, user: res.user };
    setStoredAuth(nextAuth);
    setAuth(nextAuth);
    setSessionExpired(false);
    return nextAuth;
  };

  const register = async (payload) => {
    const res = await authApi.register(payload);
    const nextAuth = { token: res.token, user: res.user };
    setStoredAuth(nextAuth);
    setAuth(nextAuth);
    setSessionExpired(false);
    return nextAuth;
  };

  const refreshProfile = async () => {
    const user = await userApi.getMe();
    setAuth((prev) => {
      if (!prev) return prev;
      const next = { ...prev, user };
      setStoredAuth(next);
      return next;
    });
    return user;
  };

  return (
    <AuthContext.Provider
      value={{
        token: auth?.token || null,
        user: auth?.user || null,
        isAuthenticated: Boolean(auth?.token && !isJwtExpired(auth.token)),
        sessionExpired,
        clearSessionExpired: () => setSessionExpired(false),
        login,
        register,
        logout,
        refreshProfile
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}
