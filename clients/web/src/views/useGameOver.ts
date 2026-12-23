import { useEffect, useState } from 'react';
import { useAuth } from '../auth/AuthProvider.tsx';
import type { OwnEntity } from '../game/turn.ts';
import { getResource } from '../resources/worldApi.ts';
import { gameResult, type GameResult } from './gameFacts.ts';

/**
 * How the game went, once the user's entity this page saw is gone and the game is over. A game's status isn't
 * published, so it is read when the entity goes: a death closes the game in the same transaction. Null while it is
 * here, and when it only left by stairs.
 */
export function useGameOver(gameId: string, own: OwnEntity | null): GameResult | null {
  const { authRequest } = useAuth();
  const [seen, setSeen] = useState(false);
  const [result, setResult] = useState<GameResult | null>(null);
  if (own !== null && !seen) setSeen(true);
  const gone = seen && own === null;
  useEffect(() => {
    if (!gone) return;
    const controller = new AbortController();
    getResource(authRequest, gameId, { signal: controller.signal }).then(
      (game) => setResult(game ? gameResult(game) : null),
      () => {}, // the game's own page says it; the map stays as it is
    );
    return () => controller.abort();
  }, [gone, authRequest, gameId]);
  return gone ? result : null;
}
