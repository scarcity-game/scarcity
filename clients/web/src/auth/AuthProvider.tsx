import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react';
import * as authApi from '../api/auth.ts';
import type { Credentials, User } from '../api/auth.ts';
import { apiRequest, isAbortError, isApiError, type RequestOptions } from '../api/client.ts';
import {
  clearStoredSession,
  loadStoredSession,
  storeSession,
  type Session,
} from './sessionStore.ts';
import { useRenew, useRenewalTimer, type Renew } from './useRenewal.ts';

/**
 * - `checking`: a session was restored from sessionStorage and is being
 *   validated with GET /api/auth/me. Neither logged in nor out yet.
 * - `anonymous`: no session. `reason` says why a previous one ended, if any.
 * - `authenticated`: a session whose token the server accepted.
 */
export type AuthState =
  | { status: 'checking'; session: Session }
  | { status: 'anonymous'; reason: SessionEndReason | null }
  | { status: 'authenticated'; session: Session };

/** `logout`: the player chose to; `expired`: it can't be renewed; `unauthorized`: a new token was refused too. */
export type SessionEndReason = 'logout' | 'expired' | 'unauthorized';

export type AuthStatus = AuthState['status'];

export interface AuthContextValue {
  status: AuthStatus;
  /** The logged-in user (also set while `checking`, from storage). */
  user: User | null;
  /** How a socket gets the token to send now, and a session past one the server refused. Never changes. */
  socketAuth: { getToken: () => string | null; renew: Renew };
  /** Why the last session ended, while `anonymous` (null if there was none). */
  endReason: SessionEndReason | null;
  /** POST /login, then GET /me with the new token; starts the session. */
  login(credentials: Credentials): Promise<User>;
  /** POST /register only; the caller logs in afterwards. */
  register(credentials: Credentials): Promise<User>;
  /** Forgets the session, and tells the server never to renew it. */
  logout(): void;
  /**
   * `apiRequest` with the session's Bearer token. After a 401 the session is renewed and the request
   * sent once more. If it can't be, the session ends and protected views fall back to the login page.
   */
  authRequest<T>(path: string, options?: Omit<RequestOptions, 'token'>): Promise<T>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

function initialState(): AuthState {
  const stored = loadStoredSession();
  if (!stored) return { status: 'anonymous', reason: null };
  return { status: 'checking', session: stored };
}

interface SessionControls {
  state: AuthState;
  setState: (state: AuthState) => void;
  sessionRef: { current: Session | null };
  startSession: (next: Session) => void;
  endSession: (reason: SessionEndReason) => void;
  endSessionIfCurrent: (token: string, reason: SessionEndReason) => void;
}

function useSessionControls(): SessionControls {
  const [state, setState] = useState<AuthState>(initialState);
  const session = state.status === 'anonymous' ? null : state.session;
  const sessionRef = useRef<Session | null>(session);
  sessionRef.current = session;

  const startSession = useCallback((next: Session) => {
    sessionRef.current = next;
    storeSession(next);
    setState({ status: 'authenticated', session: next });
  }, []);

  const endSession = useCallback((reason: SessionEndReason) => {
    sessionRef.current = null;
    clearStoredSession();
    setState({ status: 'anonymous', reason });
  }, []);

  // Ends the session only if `token` is still the current one, so a late 401
  // for an old token does not log out a newer session.
  const endSessionIfCurrent = useCallback(
    (token: string, reason: SessionEndReason) => {
      if (sessionRef.current?.token === token) endSession(reason);
    },
    [endSession],
  );

  return { state, setState, sessionRef, startSession, endSession, endSessionIfCurrent };
}

// Validate a restored session against the server.
function useSessionCheck(controls: SessionControls, renew: Renew): void {
  const { state, setState, sessionRef, startSession } = controls;
  const checkingToken = state.status === 'checking' ? state.session.token : null;
  useEffect(() => {
    if (checkingToken === null) return;
    const controller = new AbortController();
    authApi.me(checkingToken, controller.signal).then(
      (user) => {
        const current = sessionRef.current;
        if (controller.signal.aborted || current?.token !== checkingToken) return;
        startSession({ ...current, user });
      },
      (err: unknown) => {
        if (controller.signal.aborted || isAbortError(err)) return;
        if (isUnauthorized(err)) void renew(checkingToken).then((renewed) => renewed || keep());
        else keep();
      },
    );
    // Server unreachable or erroring: keep the stored session rather than logging the player out because of an
    // outage. The next authenticated call will end it if it really is over.
    function keep() {
      const current = sessionRef.current;
      if (!controller.signal.aborted && current?.token === checkingToken) {
        setState({ status: 'authenticated', session: current });
      }
    }
    return () => controller.abort();
  }, [checkingToken, sessionRef, setState, startSession, renew]);
}

type AuthRequest = AuthContextValue['authRequest'];

function useAuthRequest(controls: SessionControls, renew: Renew): AuthRequest {
  const { sessionRef, endSessionIfCurrent } = controls;
  return useCallback(
    async <T,>(path: string, options: Omit<RequestOptions, 'token'> = {}): Promise<T> => {
      function send(token: string | null) {
        return apiRequest<T>(path, { ...options, token });
      }
      const token = sessionRef.current?.token ?? null;
      try {
        return await send(token);
      } catch (err) {
        if (token === null || !isUnauthorized(err) || !(await renew(token))) throw err;
      }
      const renewed = sessionRef.current!.token;
      return send(renewed).catch((err: unknown) => {
        if (isUnauthorized(err)) endSessionIfCurrent(renewed, 'unauthorized');
        throw err;
      });
    },
    [sessionRef, endSessionIfCurrent, renew],
  );
}

function isUnauthorized(err: unknown): boolean {
  return isApiError(err) && err.status === 401;
}

type AuthActions = Pick<AuthContextValue, 'login' | 'register' | 'logout'>;

function useAuthActions({ startSession, endSession }: SessionControls): AuthActions {
  const logout = useCallback(() => {
    endSession('logout');
    // Unreachable: the session is forgotten here anyway, and ends by itself on the server.
    authApi.logout().catch(() => {});
  }, [endSession]);
  const login = useCallback(
    async (credentials: Credentials) => {
      const issued = await authApi.login(credentials);
      const user = await authApi.me(issued.token);
      startSession({ token: issued.token, expiresAt: issued.expiresAt, user });
      return user;
    },
    [startSession],
  );
  const register = useCallback((credentials: Credentials) => authApi.register(credentials), []);
  return useMemo(() => ({ login, register, logout }), [login, register, logout]);
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const controls = useSessionControls();
  const { state } = controls;
  const session = state.status === 'anonymous' ? null : state.session;
  const renew = useRenew(controls);
  useSessionCheck(controls, renew);
  useRenewalTimer(session, renew);
  const actions = useAuthActions(controls);
  const authRequest = useAuthRequest(controls, renew);
  const { sessionRef } = controls;
  const socketAuth = useMemo(
    () => ({ getToken: () => sessionRef.current?.token ?? null, renew }),
    [sessionRef, renew],
  );

  const value = useMemo<AuthContextValue>(
    () => ({
      status: state.status,
      user: session?.user ?? null,
      socketAuth,
      endReason: state.status === 'anonymous' ? state.reason : null,
      ...actions,
      authRequest,
    }),
    [state, session, actions, authRequest, socketAuth],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const value = useContext(AuthContext);
  if (!value) throw new Error('useAuth must be used inside <AuthProvider>');
  return value;
}
