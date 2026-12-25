// The high scores (`docs/games.md`, "High scores").
import type { Page, Request } from '../resources/worldApi.ts';
import type { GameResult, Owner } from '../views/gameFacts.ts';

/** How one descent that ended in its character's death went. */
export interface Score {
  game: string;
  owner?: Owner;
  result: GameResult;
  /** The wall time of the death, ISO 8601. */
  diedAt: string;
}

/** One page of the scores, the best first; `page` is from 0. */
export function listScores(
  request: Request,
  page: number,
  signal?: AbortSignal,
): Promise<Page<Score>> {
  return request<Page<Score>>(`/api/world/scores?page=${page}`, { signal });
}
