import { useSyncExternalStore } from 'react';

/**
 * Whether the server has another build than the one this tab runs. A build is known by the entry
 * file `index.html` names, which carries the git sha and a content hash (`buildNames.ts`).
 */
export const CHECK_INTERVAL_MS = 5 * 60_000;

interface Seen {
  /** The entry file the server names, when it isn't the one running. */
  live: string | null;
  /** A lazy chunk failed to load: the build it belongs to is most likely gone. */
  chunkMissing: boolean;
  /** The live entry file the user was told of and dismissed. */
  dismissed: string | null;
}

const NOTHING_SEEN: Seen = { live: null, chunkMissing: false, dismissed: null };
let seen = NOTHING_SEEN;
const listeners = new Set<() => void>();

function publish(change: Partial<Seen>): void {
  seen = { ...seen, ...change };
  for (const listener of [...listeners]) listener();
}

/** The built entry file a page names; null for the dev server's page, or one that isn't ours. */
function entryOf(page: Document): string | null {
  return page.querySelector('script[type="module"][src^="/assets/"]')?.getAttribute('src') ?? null;
}

async function liveEntry(): Promise<string | null> {
  try {
    const response = await fetch('/index.html', { cache: 'no-store' });
    if (!response.ok) return null;
    return entryOf(new DOMParser().parseFromString(await response.text(), 'text/html'));
  } catch {
    return null; // Offline, or the server is restarting: the next check tells.
  }
}

/**
 * Looks for another build every few minutes while the tab is visible, when it becomes visible, and
 * when a lazy chunk fails to load. Does nothing on the dev server. Returns what stops it.
 */
export function watchForNewBuild(): () => void {
  const running = entryOf(document);
  if (running === null) return () => {};

  // The latest answer counts: during a rollout an old pod may still answer after a new one.
  async function check(): Promise<void> {
    const live = await liveEntry();
    if (live !== null) publish({ live: live === running ? null : live });
  }
  function checkIfVisible(): void {
    if (document.visibilityState === 'visible') void check();
  }
  // Not cancelled: whoever asked for the chunk still gets the error.
  function onPreloadError(): void {
    publish({ chunkMissing: true });
    void check();
  }

  const timer = window.setInterval(checkIfVisible, CHECK_INTERVAL_MS);
  document.addEventListener('visibilitychange', checkIfVisible);
  window.addEventListener('vite:preloadError', onPreloadError);
  return () => {
    window.clearInterval(timer);
    document.removeEventListener('visibilitychange', checkIfVisible);
    window.removeEventListener('vite:preloadError', onPreloadError);
    publish(NOTHING_SEEN);
  };
}

/** Hides the notice until yet another build is live or another chunk is missing. */
export function dismissNewBuild(): void {
  publish({ chunkMissing: false, dismissed: seen.live });
}

function isNewBuildOut(): boolean {
  return seen.chunkMissing || (seen.live !== null && seen.live !== seen.dismissed);
}

function subscribe(listener: () => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

/** True while there is a new build to tell the user of. */
export function useNewBuild(): boolean {
  return useSyncExternalStore(subscribe, isNewBuildOut);
}
