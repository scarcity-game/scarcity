// The high scores (`docs/games.md`, "High scores").
import type { Page, Request } from '../resources/worldApi.ts';
import type { GameResult, Owner } from '../views/gameFacts.ts';

/** How one descent that its character won, or whose death ended it, went. */
export interface Score {
  game: string;
  owner?: Owner;
  result: GameResult;
  /** Whether the character won it; else it died. */
  won: boolean;
  /** The wall time of the win or the death, ISO 8601. */
  endedAt: string;
}

/** One page of the scores, the best first; `page` is from 0. */
export function listScores(
  request: Request,
  page: number,
  signal?: AbortSignal,
): Promise<Page<Score>> {
  return request<Page<Score>>(`/api/world/scores?page=${page}`, { signal });
}
