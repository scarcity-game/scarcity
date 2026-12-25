import { useEffect, useState } from 'react';
import { getStuckTurn, type StuckTurn } from '../api/stuckTurn.ts';
import { useAuth } from '../auth/AuthProvider.tsx';

/** How long nothing has changed before the server is asked (ms): others' turns take less, and it needs about 3 s to tell. */
const FIRST_ASK_MS = 3000;
const ASK_AGAIN_MS = 5000;

/** Asks after a while, and again and again; tells every answer until it is cancelled. Returns how to cancel. */
function keepAsking(
  ask: (signal: AbortSignal) => Promise<StuckTurn>,
  tell: (answer: StuckTurn) => void,
): () => void {
  const reading = new AbortController();
  let timer: ReturnType<typeof setTimeout>;
  function askIn(delay: number) {
    timer = setTimeout(() => {
      ask(reading.signal)
        .then((answer) => {
          if (!reading.signal.aborted) tell(answer);
        })
        .catch(() => {}) // no answer says nothing new: the last one stands
        .finally(() => {
          if (!reading.signal.aborted) askIn(ASK_AGAIN_MS);
        });
    }, delay);
  }
  askIn(FIRST_ASK_MS);
  return () => {
    clearTimeout(timer);
    reading.abort();
  };
}

/**
 * The turn a bug keeps from being taken, as the server tells it; null when there is none. It is asked for only while
 * the user waits for others' turns. `waiting` names what is waited on, and is null when nothing is: an answer goes
 * when it changes.
 */
export function useStuckTurn(gameId: string, waiting: string | null): StuckTurn | null {
  const { authRequest } = useAuth();
  const [known, setKnown] = useState<{ waiting: string; turn: StuckTurn } | null>(null);
  useEffect(() => {
    if (waiting === null) return;
    return keepAsking(
      (signal) => getStuckTurn(authRequest, gameId, signal),
      (turn) => setKnown({ waiting, turn }),
    );
  }, [authRequest, gameId, waiting]);
  return known !== null && known.waiting === waiting && known.turn.stuck ? known.turn : null;
}
