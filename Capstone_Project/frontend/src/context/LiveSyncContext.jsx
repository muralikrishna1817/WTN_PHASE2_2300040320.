import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react';
import { notificationApi, reportApi } from '../api/endpoints';
import { useAuth } from './AuthContext';
import { useToast } from './ToastContext';

const LiveSyncContext = createContext(null);
const CHANNEL_NAME = 'lms_live_events';

export function LiveSyncProvider({ children }) {
  const { isAuthenticated, user } = useAuth();
  const { pushToast } = useToast();

  const [autoSync, setAutoSync] = useState(true);
  const [syncVersion, setSyncVersion] = useState(0);
  const [lastSyncedAt, setLastSyncedAt] = useState(() => new Date());
  const [unreadCount, setUnreadCount] = useState(0);
  const [overdueCount, setOverdueCount] = useState(0);
  const [syncing, setSyncing] = useState(false);

  const seenNotifIdsRef = useRef(new Set());
  const initialPollDoneRef = useRef(false);
  const channelRef = useRef(null);

  const pollAlerts = useCallback(async () => {
    if (!isAuthenticated || !user?.role) return;
    setSyncing(true);
    try {
      if (user.role === 'MEMBER') {
        const res = await notificationApi.getMyNotifications({
          page: 0,
          size: 10,
          sort: 'createdAt,desc'
        });
        const items = res?.content || [];
        const unread = items.filter((n) => !n.read);
        setUnreadCount(unread.length);

        if (initialPollDoneRef.current) {
          for (const n of unread) {
            if (!seenNotifIdsRef.current.has(n.id)) {
              pushToast(`Library Notice (${n.type})`, n.message, n.type === 'OVERDUE' ? 'warning' : 'info');
            }
          }
        }
        items.forEach((n) => seenNotifIdsRef.current.add(n.id));
        initialPollDoneRef.current = true;
      } else if (user.role === 'LIBRARIAN' || user.role === 'ADMIN') {
        const loanRep = await reportApi.getLoanReport();
        setOverdueCount(loanRep?.overdueLoans || 0);
      }
      setLastSyncedAt(new Date());
    } catch {
      // Background alert polling is best-effort
    } finally {
      setSyncing(false);
    }
  }, [isAuthenticated, user?.role, pushToast]);

  const triggerRefresh = useCallback((reason = 'update') => {
    setSyncVersion((v) => v + 1);
    setLastSyncedAt(new Date());
    pollAlerts();
    try {
      channelRef.current?.postMessage({ type: 'SYNC', reason, at: Date.now() });
    } catch {
      // Ignore BroadcastChannel errors in test/restricted environments
    }
  }, [pollAlerts]);

  useEffect(() => {
    seenNotifIdsRef.current = new Set();
    initialPollDoneRef.current = false;
    setUnreadCount(0);
    setOverdueCount(0);
  }, [user?.id]);

  useEffect(() => {
    if (typeof BroadcastChannel === 'undefined') return undefined;
    const ch = new BroadcastChannel(CHANNEL_NAME);
    channelRef.current = ch;
    ch.onmessage = () => {
      setSyncVersion((v) => v + 1);
      setLastSyncedAt(new Date());
      pollAlerts();
    };
    return () => {
      ch.close();
      channelRef.current = null;
    };
  }, [pollAlerts]);

  useEffect(() => {
    if (!isAuthenticated) return undefined;
    pollAlerts();
    if (!autoSync) return undefined;

    const timer = setInterval(() => {
      if (document.visibilityState === 'visible') {
        setSyncVersion((v) => v + 1);
        pollAlerts();
      }
    }, 5000);

    const onFocus = () => {
      setSyncVersion((v) => v + 1);
      pollAlerts();
    };
    window.addEventListener('focus', onFocus);

    return () => {
      clearInterval(timer);
      window.removeEventListener('focus', onFocus);
    };
  }, [isAuthenticated, autoSync, pollAlerts]);

  return (
    <LiveSyncContext.Provider
      value={{
        autoSync,
        setAutoSync,
        syncVersion,
        lastSyncedAt,
        unreadCount,
        overdueCount,
        syncing,
        triggerRefresh
      }}
    >
      {children}
    </LiveSyncContext.Provider>
  );
}

export function useLiveSync() {
  const ctx = useContext(LiveSyncContext);
  if (!ctx) {
    return {
      autoSync: false,
      setAutoSync: () => {},
      syncVersion: 0,
      lastSyncedAt: new Date(),
      unreadCount: 0,
      overdueCount: 0,
      syncing: false,
      triggerRefresh: () => {}
    };
  }
  return ctx;
}
