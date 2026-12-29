import { act, render, screen, waitFor, within } from '@testing-library/react';
import { StrictMode, useState } from 'react';
import { MemoryRouter } from 'react-router';
import { App } from '../App.tsx';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { errorMessage } from '../api/client.ts';
import {
  ALICE,
  deferred,
  json,
  mockApi,
  problem,
  readStoredSession,
  storeTestSession,
  tokenResponse,
} from '../test/mockApi.ts';
import { currentLocation, renderAt } from '../test/renderAt.tsx';
import { AuthProvider, useAuth } from './AuthProvider.tsx';

function header() {
  return within(screen.getByRole('banner'));
}

describe('session restore', () => {
  it('validates a stored token via /me, showing "checking" rather than logged out meanwhile', async () => {
    storeTestSession({ token: 'stored-jwt' });
    const me = deferred<Response>();
    const api = mockApi({ 'GET /api/auth/me': () => me.promise });
    renderAt('/');

    expect(header().getByText('Checking session…')).toBeInTheDocument();
    expect(header().queryByRole('link', { name: 'Log in' })).toBeNull();
    expect(screen.queryByText(/to play\./)).toBeNull();
    expect(screen.queryByText(/Welcome/)).toBeNull();

    await act(async () => {
      me.resolve(json(200, { ...ALICE, username: 'Alice' }));
    });

    expect(await screen.findByText(/Welcome, Alice\./)).toBeInTheDocument();
    expect(api.requests.map((request) => request.headers.get('Authorization'))).toContain(
      'Bearer stored-jwt',
    );
    // The fresh user from /me replaces the stored copy.
    expect(readStoredSession()?.user.username).toBe('Alice');
  });

  it('restores the session under StrictMode (effects run twice)', async () => {
    storeTestSession();
    mockApi({ 'GET /api/auth/me': () => json(200, ALICE) });
    render(
      <StrictMode>
        <MemoryRouter>
          <App />
        </MemoryRouter>
      </StrictMode>,
    );
    expect(await screen.findByText(/Welcome, alice\./)).toBeInTheDocument();
  });

  it('clears the session when /me answers 401 and it cannot be renewed', async () => {
    storeTestSession();
    mockApi({
      'GET /api/auth/me': () => problem(401, { detail: 'Invalid token' }),
      'POST /api/auth/refresh': () => problem(401),
    });
    renderAt('/');

    expect(await header().findByRole('link', { name: 'Log in' })).toBeInTheDocument();
    expect(screen.getByText(/to play\./)).toBeInTheDocument();
    expect(readStoredSession()).toBeNull();
  });

  it('keeps the stored session when /me cannot be reached (outage, not a bad token)', async () => {
    storeTestSession();
    mockApi({ 'GET /api/auth/me': () => Promise.reject(new TypeError('Failed to fetch')) });
    renderAt('/');

    expect(await screen.findByText(/Welcome, alice\./)).toBeInTheDocument();
    expect(readStoredSession()).not.toBeNull();
  });

  it('renews a stored session whose token has run out', async () => {
    storeTestSession({ expiresAt: new Date(Date.now() - 1000).toISOString() });
    const api = mockApi({
      'GET /api/auth/me': () => problem(401),
      'POST /api/auth/refresh': () => tokenResponse('next-jwt'),
    });
    renderAt('/');

    expect(await screen.findByText(/Welcome, alice\./)).toBeInTheDocument();
    expect(readStoredSession()?.token).toBe('next-jwt');
    expect(api.requests.at(-1)?.body).toEqual({ user: ALICE.id });
  });

  it('works when sessionStorage throws', async () => {
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new DOMException('denied', 'SecurityError');
    });
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new DOMException('denied', 'SecurityError');
    });
    renderAt('/');
    expect(header().getByRole('link', { name: 'Log in' })).toBeInTheDocument();
  });
});

describe('renewal while the page is open', () => {
  const MINUTE = 60_000;

  beforeEach(() => {
    vi.useFakeTimers();
  });
  afterEach(() => {
    vi.useRealTimers();
  });

  async function openWith(refresh: () => Response | Promise<Response>) {
    storeTestSession();
    const api = mockApi({
      'GET /api/auth/me': () => json(200, ALICE),
      'POST /api/auth/refresh': refresh,
    });
    renderAt('/');
    await act(() => vi.advanceTimersByTimeAsync(0));
    expect(screen.getByText(/Welcome, alice\./)).toBeInTheDocument();
    return () => api.requests.filter((request) => request.path === '/api/auth/refresh').length;
  }

  /** Minute by minute, so that each renewal's timer is set before time goes on. */
  async function pass(minutes: number) {
    for (let minute = 0; minute < minutes; minute++) {
      await act(() => vi.advanceTimersByTimeAsync(MINUTE));
    }
  }

  it('renews ahead of the expiry, again and again', async () => {
    const renewals = await openWith(() => tokenResponse('next-jwt'));
    await pass(39);
    expect(renewals()).toBe(0);
    await pass(2);
    expect(renewals()).toBe(1);
    expect(readStoredSession()?.token).toBe('next-jwt');
    await pass(5 * 60);
    expect(renewals()).toBeGreaterThan(6);
    expect(screen.getByText(/Welcome, alice\./)).toBeInTheDocument();
  });

  it('ends the session when the server refuses to renew it', async () => {
    await openWith(() => problem(401));
    await pass(41);
    expect(header().getByRole('link', { name: 'Log in' })).toBeInTheDocument();
    expect(readStoredSession()).toBeNull();
  });

  it('keeps the session through an outage, trying once a minute', async () => {
    let up = false;
    const renewals = await openWith(() => (up ? tokenResponse('next-jwt') : problem(503)));
    await pass(70);
    expect(screen.getByText(/Welcome, alice\./)).toBeInTheDocument();
    expect(renewals()).toBeLessThan(31);
    up = true;
    await pass(1);
    expect(readStoredSession()?.token).toBe('next-jwt');
  });

  it('renews at once on return to a tab whose timers were paused', async () => {
    const renewals = await openWith(() => tokenResponse('next-jwt'));
    vi.setSystemTime(Date.now() + 3 * 60 * MINUTE);
    await act(async () => {
      window.dispatchEvent(new Event('focus'));
      await vi.advanceTimersByTimeAsync(0);
    });
    expect(renewals()).toBe(1);
    expect(readStoredSession()?.token).toBe('next-jwt');
  });

  it('does not hammer the server when the clock of the page is far ahead', async () => {
    const past = new Date(Date.now() - 60 * MINUTE).toISOString();
    const renewals = await openWith(() => tokenResponse('next-jwt', past));
    await pass(50);
    expect(renewals()).toBeLessThan(12);
  });
});

describe('logout', () => {
  it('clears the session client side and shows the logged-out header', async () => {
    storeTestSession();
    const api = mockApi({
      'GET /api/auth/me': () => json(200, ALICE),
      'POST /api/auth/logout': () => new Response(null, { status: 204 }),
    });
    renderAt('/play');
    expect(await screen.findByRole('heading', { name: 'Play' })).toBeInTheDocument();

    act(() => {
      header().getByRole('button', { name: 'Log out' }).click();
    });

    expect(readStoredSession()).toBeNull();
    expect(header().getByRole('link', { name: 'Log in' })).toBeInTheDocument();
    expect(header().getByRole('link', { name: 'Register' })).toBeInTheDocument();
    expect(header().queryByText('alice')).toBeNull();
    expect(currentLocation()).toBe('/');
    expect(api.requests.map((request) => request.path)).toEqual([
      '/api/auth/me',
      '/api/auth/logout',
    ]);
  });
});

describe('authRequest', () => {
  function Probe() {
    const { authRequest, status } = useAuth();
    const [result, setResult] = useState('');
    return (
      <>
        <p>status: {status}</p>
        <button
          onClick={() => {
            authRequest<{ hp: number }>('/api/world/me').then(
              (body) => setResult(`hp ${body.hp}`),
              (err: unknown) => setResult(errorMessage(err)),
            );
          }}
        >
          call
        </button>
        <p>result: {result}</p>
      </>
    );
  }

  async function call() {
    render(
      <AuthProvider>
        <Probe />
      </AuthProvider>,
    );
    expect(await screen.findByText('status: authenticated')).toBeInTheDocument();
    screen.getByRole('button', { name: 'call' }).click();
  }

  it('renews after a 401 and sends the request once more', async () => {
    storeTestSession({ token: 'stored-jwt' });
    const api = mockApi({
      'GET /api/auth/me': () => json(200, ALICE),
      'GET /api/world/me': [() => problem(401), () => json(200, { hp: 4.2 })],
      'POST /api/auth/refresh': () => tokenResponse('next-jwt'),
    });
    await call();
    expect(await screen.findByText('result: hp 4.2')).toBeInTheDocument();
    const sent = api.requests.filter((request) => request.path === '/api/world/me');
    expect(sent.map((request) => request.headers.get('Authorization'))).toEqual([
      'Bearer stored-jwt',
      'Bearer next-jwt',
    ]);
    expect(screen.getByText('status: authenticated')).toBeInTheDocument();
  });

  it('ends the session when the new token is refused too', async () => {
    storeTestSession();
    mockApi({
      'GET /api/auth/me': () => json(200, ALICE),
      'GET /api/world/me': () => problem(401, { detail: 'Unknown key' }),
      'POST /api/auth/refresh': () => tokenResponse('next-jwt'),
    });
    await call();
    expect(await screen.findByText('result: Unknown key')).toBeInTheDocument();
    expect(await screen.findByText('status: anonymous')).toBeInTheDocument();
  });

  it('sends the Bearer token, and a 401 ends a session that cannot be renewed', async () => {
    storeTestSession({ token: 'stored-jwt' });
    const api = mockApi({
      'GET /api/auth/me': () => json(200, ALICE),
      'GET /api/world/me': [
        () => json(200, { hp: 4.2 }),
        () => problem(401, { detail: 'Token expired' }),
      ],
      'POST /api/auth/refresh': () => problem(401),
    });
    render(
      <AuthProvider>
        <Probe />
      </AuthProvider>,
    );
    expect(await screen.findByText('status: authenticated')).toBeInTheDocument();

    screen.getByRole('button', { name: 'call' }).click();
    expect(await screen.findByText('result: hp 4.2')).toBeInTheDocument();
    const worldCall = api.requests.find((request) => request.path === '/api/world/me');
    expect(worldCall?.headers.get('Authorization')).toBe('Bearer stored-jwt');

    screen.getByRole('button', { name: 'call' }).click();
    expect(await screen.findByText('result: Token expired')).toBeInTheDocument();
    await waitFor(() => expect(screen.getByText('status: anonymous')).toBeInTheDocument());
    expect(readStoredSession()).toBeNull();
  });
});
