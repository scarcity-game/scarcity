// Odds (`docs/actions.md` "Odds"): what an action would draw, worked out by the server's own rules.
import type { Request } from '../resources/worldApi.ts';

/** What a strike would draw. */
export interface StrikeOdds {
  /** The hit draw, a gaussian that hits above 0, and the probability that it does. */
  hit: { mean: number; sd: number; chance: number };
  /** The hp a hit takes, after armour: a gaussian truncated at 0. */
  damage: { mean: number; sd: number };
  /** Seconds. */
  duration: number;
}

export function getStrikeOdds(
  request: Request,
  striker: string,
  target: string,
  signal?: AbortSignal,
): Promise<StrikeOdds> {
  const query = `striker=${encodeURIComponent(striker)}&target=${encodeURIComponent(target)}`;
  return request<StrikeOdds>(`/api/world/odds/strike?${query}`, { signal });
}
