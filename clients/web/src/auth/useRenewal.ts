// Keeps the session going while the page is open (docs/decisions.md, "Renewal").
import { useCallback, useEffect, useRef, useState } from 'react';
import * as authApi from '../api/auth.ts';
import { isApiError } from '../api/client.ts';
import { msUntilExpiry, type Session } from './sessionStore.ts';

/** The share of a token's life after which it is renewed. */
const RENEW_AT = 2 / 3;

/** The least wait before a renewal: between tries in an outage, and when the page's clock is wrong. */
export const LEAST_WAIT_MS = 60_000;

// setTimeout's delay is a signed 32-bit int; longer delays fire immediately.
const MAX_TIMER_DELAY = 2_147_483_647;

/** What renewing needs of the session. */
export interface Renewable {
  sessionRef: { current: Session | null };
  startSession: (next: Session) => void;
  endSessionIfCurrent: (token: string, reason: 'expired') => void;
}

/**
 * Gets a session past `token`, which was refused or soon will be. Resolves to whether there is one now. A refusal ends
 * the session; an outage doesn't.
 */
export type Renew = (token: string) => Promise<boolean>;

export function useRenew({ sessionRef, startSession, endSessionIfCurrent }: Renewable): Renew {
  // One at a time: requests refused together wait for the same renewal.
  const inFlight = useRef<Promise<boolean> | null>(null);
  return useCallback(
    (token) => {
      const current = sessionRef.current;
      if (current === null) return Promise.resolve(false);
      if (current.token !== token) return Promise.resolve(true);
      inFlight.current ??= authApi
        .refresh(current.user.id)
        .then(
          ({ token: next, expiresAt }) => {
            if (sessionRef.current?.token === token) {
              startSession({ token: next, expiresAt, user: current.user });
            }
            return sessionRef.current !== null;
          },
          (err: unknown) => {
            if (isRefusal(err)) endSessionIfCurrent(token, 'expired');
            return false;
          },
        )
        .finally(() => {
          inFlight.current = null;
        });
      return inFlight.current;
    },
    [sessionRef, startSession, endSessionIfCurrent],
  );
}

function isRefusal(err: unknown): boolean {
  return isApiError(err) && err.status >= 400 && err.status < 500;
}

/** Renews `session` ahead of its expiry: by a timer, and on return to a tab whose timers were paused. */
export function useRenewalTimer(session: Session | null, renew: Renew): void {
  const [failures, setFailures] = useState(0);
  const token = session?.token ?? null;
  const expiresAt = session?.expiresAt ?? null;
  useEffect(() => {
    if (token === null || expiresAt === null) return;
    const wait = Math.max(LEAST_WAIT_MS, RENEW_AT * msUntilExpiry({ expiresAt }));
    const due = Date.now() + wait;
    let live = true;
    function renewNow() {
      void renew(token!).then((renewed) => {
        if (live && !renewed) setFailures((count) => count + 1);
      });
    }
    function onReturn() {
      if (document.visibilityState === 'visible' && Date.now() >= due) renewNow();
    }
    const timer = window.setTimeout(renewNow, Math.min(wait, MAX_TIMER_DELAY));
    window.addEventListener('focus', onReturn);
    document.addEventListener('visibilitychange', onReturn);
    return () => {
      live = false;
      window.clearTimeout(timer);
      window.removeEventListener('focus', onReturn);
      document.removeEventListener('visibilitychange', onReturn);
    };
  }, [token, expiresAt, failures, renew]);
}
