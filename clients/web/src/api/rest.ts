// Resting until whole (`docs/actions.md`): the server rests a while and says whether to go on.
import type { Request } from '../resources/worldApi.ts';
import type { IntentResult } from './intents.ts';

/** Why a rest is over; the words are in `src/game/control/whyOver.ts`. */
export type RestEnd = 'whole' | 'hurt' | 'mob-in-sight' | 'cut-short';

export interface RestResult extends IntentResult {
  /** Rest again. */
  more: boolean;
  /** Why there is no more. */
  ended?: RestEnd;
  /** The mob that came into sight. */
  mob?: string;
}

/** Rests `entity` toward having all its hp, chosen on `ifVersion` of it. */
export function postRest(request: Request, entity: string, ifVersion: number): Promise<RestResult> {
  return request<RestResult>('/api/world/rest', { method: 'POST', body: { entity, ifVersion } });
}
