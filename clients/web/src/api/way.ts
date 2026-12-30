// Going somewhere (`docs/actions.md`, "Going somewhere" and "The way there"): the server plans, walks and says when to
// stop.
import type { Point } from '../resources/fields.ts';
import type { Request } from '../resources/worldApi.ts';
import type { IntentResult } from './intents.ts';

/** The kinds of things a walk picks up in passing, as the player says which. */
export const PICK_UP_KINDS = [
  'throwable',
  'potion',
  'jewellery',
  'weapon',
  'armour',
  'other',
] as const;
export type PickUpKind = (typeof PICK_UP_KINDS)[number];

/** Where to: whatever there is to pick up, a point, or up to a creature as near as `distance`, in metres or in reach of a strike or a throw of `item`. */
export type Destination = (
  | { to: Point }
  | { to: 'loot' }
  | { to: string; distance: number | 'strike' | 'throw'; item?: string }
) & {
  /** What is picked up on the way there. */
  pickUp?: readonly PickUpKind[];
};

export interface Way {
  /** The end of each straight leg, in order; none when the entity is there. */
  legs: Point[];
  /** Metres. */
  length: number;
  /** It is the one step a walk there takes now, not all the way. */
  oneStep: boolean;
}

/** Why a walk is over; the words are in `src/game/control/walk.ts`. */
export type WalkEnd =
  | 'arrived'
  | 'no-way'
  | 'blocked'
  | 'gone'
  | 'out-of-sight'
  | 'hurt'
  | 'mob-in-sight'
  | 'cut-short'
  | 'one-step'
  | 'nothing-left';

export interface GoResult extends IntentResult {
  /** Go again for the next step. */
  more: boolean;
  /** Why there is no more. */
  ended?: WalkEnd;
  /** The mob that came into sight. */
  mob?: string;
}

function queryOf(entity: string, { pickUp = [], ...destination }: Destination): string {
  if (destination.to === 'loot')
    return new URLSearchParams({ entity, to: 'loot', pickUp: pickUp.join() }).toString();
  if (typeof destination.to !== 'string')
    return new URLSearchParams({
      entity,
      x: String(destination.to.x),
      y: String(destination.to.y),
    }).toString();
  const { to, ...near } = destination as Extract<Destination, { distance: unknown }>;
  const item = near.item === undefined ? [] : [['item', near.item]];
  return new URLSearchParams([
    ['entity', entity],
    ['to', to],
    ['distance', String(near.distance)],
    ...item,
  ]).toString();
}

/** The way for `entity` to `destination`; null when there is none. */
export async function getWay(
  request: Request,
  entity: string,
  destination: Destination,
  signal?: AbortSignal,
): Promise<Way | null> {
  const path = `/api/world/way?${queryOf(entity, destination)}`;
  const answer = await request<{ way: Way | null }>(path, { signal });
  return answer.way;
}

/** Walks `entity` toward `destination` for a second of game time at most, chosen on `ifVersion` of it. */
export function postGo(
  request: Request,
  entity: string,
  destination: Destination,
  ifVersion: number,
): Promise<GoResult> {
  return request<GoResult>('/api/world/go', {
    method: 'POST',
    body: { entity, ifVersion, ...destination },
  });
}
