import { useEffect, useState } from 'react';
import { useAuth } from '../auth/AuthProvider.tsx';
import type { OwnEntity } from '../game/turn.ts';
import { getResource } from '../resources/worldApi.ts';
import { gameResult, type EndedGame } from './gameFacts.ts';

/**
 * How the game went, once the user's entity this page saw is gone, or holds the prize, and the game is over. A game's
 * status isn't published, so it is read then: a death, or picking the prize up, closes the game in the same
 * transaction. Null while it is played, and when the entity only left by stairs.
 */
export function useGameOver(gameId: string, own: OwnEntity | null): EndedGame | null {
  const { authRequest } = useAuth();
  const [seen, setSeen] = useState(false);
  const [result, setResult] = useState<EndedGame | null>(null);
  if (own !== null && !seen) setSeen(true);
  const over = own === null ? seen : typeof own.entity.might === 'number';
  useEffect(() => {
    if (!over) return;
    const controller = new AbortController();
    getResource(authRequest, gameId, { signal: controller.signal }).then(
      (game) => setResult(game ? gameResult(game) : null),
      () => {}, // the game's own page says it; the map stays as it is
    );
    return () => controller.abort();
  }, [over, authRequest, gameId]);
  return over ? result : null;
}
