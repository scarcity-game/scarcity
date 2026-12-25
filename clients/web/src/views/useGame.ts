import { useEffect, useState } from 'react';
import { useAuth } from '../auth/AuthProvider.tsx';
import type { Resource } from '../resources/cache.ts';
import { getResource } from '../resources/worldApi.ts';

/** The game as it was when the page opened: read once. Undefined until it arrives, and when it can't be read. */
export function useGame(gameId: string): Resource | undefined {
  const { authRequest } = useAuth();
  const [game, setGame] = useState<Resource>();
  useEffect(() => {
    const controller = new AbortController();
    getResource(authRequest, gameId, { signal: controller.signal }).then(setGame, () => {});
    return () => controller.abort();
  }, [authRequest, gameId]);
  return game?.id === gameId ? game : undefined;
}
