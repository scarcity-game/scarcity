// Options (`docs/actions.md` "Options"): what an entity could do now from where it stands, by the server's own rules.
import type { Request } from '../resources/worldApi.ts';
import type { ActionSpec } from './intents.ts';

/** One way to act, as an intent takes it. */
export interface Option extends ActionSpec {
  /** Metres, as the action measures them: how far its aim is, and how far is near enough. */
  distance?: number;
  reach?: number;
  /** Why it can't start from here; absent when it can. */
  refusal?: 'too-far' | 'in-the-way';
}

export async function getOptions(
  request: Request,
  entity: string,
  signal?: AbortSignal,
): Promise<Option[]> {
  const path = `/api/world/options?entity=${encodeURIComponent(entity)}`;
  const { options } = await request<{ options: Option[] }>(path, { signal });
  return options;
}
