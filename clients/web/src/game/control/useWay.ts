import { useEffect, useState } from 'react';
import { worldErrorMessage } from '../../api/client.ts';
import { getWay, type Destination, type Way } from '../../api/way.ts';
import { useAuth } from '../../auth/AuthProvider.tsx';
import type { Resource } from '../../resources/cache.ts';

export interface WayAnswer {
  /** Null when there is no way, or when `error` says why it isn't known. */
  way: Way | null;
  error: string | null;
}

interface Known extends WayAnswer {
  key: string;
}

/** Asks after `delay` ms, and tells `answer` unless it was cancelled first; returns how to cancel. */
function askLater(
  ask: (signal: AbortSignal) => Promise<Way | null>,
  delay: number,
  answer: (found: WayAnswer) => void,
): () => void {
  const reading = new AbortController();
  function tell(found: WayAnswer) {
    if (!reading.signal.aborted) answer(found);
  }
  const timer = setTimeout(() => {
    ask(reading.signal).then(
      (way) => tell({ way, error: null }),
      (err: unknown) => tell({ way: null, error: worldErrorMessage(err) }),
    );
  }, delay);
  return () => {
    clearTimeout(timer);
    reading.abort();
  };
}

/**
 * The server's way for `entity`, as the view holds it, to `destination` (null: none is asked for); undefined until it
 * answers. An answer for another destination or an older version is dropped. `delay`: how long (ms) it has to stay put
 * first.
 */
export function useWay(
  entity: Resource | undefined,
  destination: Destination | null,
  delay: number,
): WayAnswer | undefined {
  const { authRequest } = useAuth();
  const [known, setKnown] = useState<Known | null>(null);
  const id = entity?.id;
  // As text, it is the same for as long as it says the same.
  const wanted = destination && JSON.stringify(destination);
  const key = `${id} ${entity?.version} ${wanted}`;
  const isKnown = known?.key === key;
  useEffect(() => {
    if (isKnown || id === undefined || wanted === null) return;
    return askLater(
      (signal) => getWay(authRequest, id, JSON.parse(wanted) as Destination, signal),
      delay,
      (found) => setKnown({ key, ...found }),
    );
  }, [authRequest, id, wanted, key, isKnown, delay]);
  return isKnown ? known : undefined;
}
