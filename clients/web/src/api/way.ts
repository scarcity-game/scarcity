// The way to a point (`docs/actions.md` "The way to a point"): planned by the server, which knows what fits where.
import type { Point } from '../components/shapes.ts';
import type { Request } from '../resources/worldApi.ts';

export interface Way {
  /** The end of each straight leg, in order; none when the entity is there. */
  legs: Point[];
  /** Metres. */
  length: number;
}

/** The way for `entity` to `to`; null when there is none. */
export async function getWay(
  request: Request,
  entity: string,
  to: Point,
  signal?: AbortSignal,
): Promise<Way | null> {
  const query = `entity=${encodeURIComponent(entity)}&x=${to.x}&y=${to.y}`;
  const answer = await request<{ way: Way | null }>(`/api/world/way?${query}`, { signal });
  return answer.way;
}
