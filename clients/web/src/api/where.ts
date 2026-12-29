// Where an entity is (`docs/actions.md`, "Where an entity is").
import type { Request } from '../resources/worldApi.ts';
import { isApiError } from './client.ts';

export interface Place {
  game: string;
  area: string;
}

/** Where `entity`, which left the area `from`, is or is on its way to; null when the user can't know. */
export async function getWhere(
  request: Request,
  entity: string,
  from: string,
  signal: AbortSignal,
): Promise<Place | null> {
  const query = new URLSearchParams({ entity, from }).toString();
  try {
    return await request<Place>(`/api/world/where?${query}`, { signal });
  } catch (err) {
    if (isApiError(err) && err.status === 404) return null;
    throw err;
  }
}
