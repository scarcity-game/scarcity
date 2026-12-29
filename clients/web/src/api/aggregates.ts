// What is kept of a game (`docs/games.md`, "Totals and notable events").
import type { Request } from '../resources/worldApi.ts';

const BASE = '/api/world/games';

/** By name; one that is absent is 0, or was not counted yet. */
export type Totals = Readonly<Record<string, number>>;

export interface GameEvent {
  /** `depth`, `bottom`, `status`, or one this client doesn't know. */
  kind: string;
  body: { depth?: number; area?: string; status?: string; closedBecause?: string };
  /** The game time. */
  time: number;
  /** ISO 8601. */
  wallTime: string;
}

export interface Aggregates {
  totals: Totals;
  /** Oldest first. */
  events: GameEvent[];
}

export function getAggregates(
  request: Request,
  gameId: string,
  signal?: AbortSignal,
): Promise<Aggregates> {
  return request<Aggregates>(`${BASE}/${encodeURIComponent(gameId)}/aggregates`, { signal });
}

/** The totals of each of these games (at most 200) that has any. */
export async function listTotals(
  request: Request,
  gameIds: readonly string[],
  signal?: AbortSignal,
): Promise<ReadonlyMap<string, Totals>> {
  if (gameIds.length === 0) return new Map();
  const query = gameIds.map((id) => `game=${encodeURIComponent(id)}`).join('&');
  const { items } = await request<{ items: { game: string; totals: Totals }[] }>(
    `${BASE}/totals?${query}`,
    { signal },
  );
  return new Map(items.map(({ game, totals }) => [game, totals]));
}
