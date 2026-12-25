import { useEffect, useState } from 'react';
import { worldErrorMessage } from '../../api/client.ts';
import { getWay, type Way } from '../../api/way.ts';
import { useAuth } from '../../auth/AuthProvider.tsx';
import type { Point } from '../../components/shapes.ts';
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
 * The server's way for `entity`, as the view holds it, to `to` (null: none is asked for); undefined until it answers.
 * An answer for another point or an older version is dropped. `delay`: how long (ms) `to` has to stay put first.
 */
export function useWay(
  entity: Resource | undefined,
  to: Point | null,
  delay: number,
): WayAnswer | undefined {
  const { authRequest } = useAuth();
  const [known, setKnown] = useState<Known | null>(null);
  const id = entity?.id;
  const { x, y } = to ?? {};
  const key = `${id} ${entity?.version} ${x} ${y}`;
  const isKnown = known?.key === key;
  useEffect(() => {
    if (isKnown || id === undefined || x === undefined || y === undefined) return;
    return askLater(
      (signal) => getWay(authRequest, id, { x, y }, signal),
      delay,
      (found) => setKnown({ key, ...found }),
    );
  }, [authRequest, id, x, y, key, isKnown, delay]);
  return isKnown ? known : undefined;
}
