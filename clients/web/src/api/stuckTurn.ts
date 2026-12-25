// Whether a bug in an intelligence service holds the player up (`docs/actions.md`, "Intelligence services").
import type { Request } from '../resources/worldApi.ts';

export interface StuckTurn {
  stuck: boolean;
  /** Whose turn it is; absent when the player's character doesn't see it. */
  entity?: string;
}

export function getStuckTurn(
  request: Request,
  gameId: string,
  signal: AbortSignal,
): Promise<StuckTurn> {
  return request<StuckTurn>(`/api/world/games/${encodeURIComponent(gameId)}/stuck-turn`, {
    signal,
  });
}
