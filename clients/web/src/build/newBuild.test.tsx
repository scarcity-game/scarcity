import { act, fireEvent, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { mockApi } from '../test/mockApi.ts';
import { renderAt } from '../test/renderAt.tsx';
import { CHECK_INTERVAL_MS, watchForNewBuild } from './newBuild.ts';

const RUNNING = '/assets/index-aaaaaaa-11111111.js';
const NEWER = '/assets/index-bbbbbbb-22222222.js';
const NEWEST = '/assets/index-ccccccc-33333333.js';

let stop: (() => void) | undefined;
let visibility: DocumentVisibilityState = 'visible';

function page(entry: string, status = 200): Response {
  const html = `<!doctype html><html><head><script type="module" crossorigin src="${entry}"></script></head></html>`;
  return new Response(html, { status, headers: { 'Content-Type': 'text/html' } });
}

/** The app running the build RUNNING, with the server's `index.html` answered by `live`. */
function open(live: () => Response, running = RUNNING) {
  const script = document.createElement('script');
  script.type = 'module';
  script.setAttribute('src', running);
  document.head.append(script);
  const api = mockApi({ 'GET /index.html': live });
  stop = watchForNewBuild();
  renderAt('/');
  return api;
}

async function nextCheck(): Promise<void> {
  await act(() => vi.advanceTimersByTimeAsync(CHECK_INTERVAL_MS));
}

async function turn(to: DocumentVisibilityState): Promise<void> {
  visibility = to;
  await act(async () => {
    document.dispatchEvent(new Event('visibilitychange'));
    await vi.advanceTimersByTimeAsync(0);
  });
}

function notice(): HTMLElement | null {
  return screen.queryByText('A new version is out.');
}

beforeEach(() => {
  vi.useFakeTimers();
  visibility = 'visible';
  vi.spyOn(document, 'visibilityState', 'get').mockImplementation(() => visibility);
});

afterEach(() => {
  act(() => stop?.());
  document.head.replaceChildren();
  vi.useRealTimers();
});

describe('new build notice', () => {
  it('shows nothing while the server has the same build', async () => {
    const { requests } = open(() => page(RUNNING));
    await nextCheck();
    expect(requests).toHaveLength(1);
    expect(notice()).toBeNull();
  });

  it('shows the notice when the server has another build', async () => {
    open(() => page(NEWER));
    expect(notice()).toBeNull();
    await nextCheck();
    expect(notice()).toBeInTheDocument();
  });

  it('checks when the tab becomes visible, and not while it is hidden', async () => {
    const { requests } = open(() => page(NEWER));
    await turn('hidden');
    await nextCheck();
    expect(requests).toHaveLength(0);
    await turn('visible');
    expect(notice()).toBeInTheDocument();
  });

  it.each([
    ['the network fails', () => Promise.reject(new TypeError('Failed to fetch')) as never],
    ['the server fails', () => page(NEWER, 503)],
    ['the page is not ours', () => new Response('<p>Log in to the wifi</p>')],
  ])('shows nothing when %s', async (_, live) => {
    const { requests } = open(live);
    await nextCheck();
    expect(requests).toHaveLength(1);
    expect(notice()).toBeNull();
  });

  it('goes by the latest answer, as an old pod may answer during a rollout', async () => {
    let live = NEWER;
    open(() => page(live));
    await nextCheck();
    live = RUNNING;
    await nextCheck();
    expect(notice()).toBeNull();
  });

  it('shows the notice when a lazy chunk is gone', async () => {
    open(() => page(RUNNING));
    await act(async () => {
      window.dispatchEvent(new Event('vite:preloadError', { cancelable: true }));
      await vi.advanceTimersByTimeAsync(0);
    });
    expect(notice()).toBeInTheDocument();
  });

  it('reloads only when asked to', async () => {
    const reload = vi.fn();
    vi.stubGlobal('location', { reload });
    open(() => page(NEWER));
    await nextCheck();
    expect(reload).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole('button', { name: 'Reload' }));
    expect(reload).toHaveBeenCalledOnce();
  });

  it('stays dismissed for that build, and comes back for the next', async () => {
    let live = NEWER;
    open(() => page(live));
    await nextCheck();
    fireEvent.click(screen.getByRole('button', { name: 'Dismiss' }));
    await nextCheck();
    expect(notice()).toBeNull();
    live = NEWEST;
    await nextCheck();
    expect(notice()).toBeInTheDocument();
  });

  it('never checks on the dev server', async () => {
    const { requests } = open(() => page(NEWER), '/src/main.tsx');
    await nextCheck();
    expect(requests).toHaveLength(0);
  });
});
