// How far from a creature a walk up to it ends: the user's choice, in the Navigate control.
import type { Resource } from '../../resources/cache.ts';
import { gapBetween, strikeReach, wallBetween } from './inReach.ts';

/** `strike`, `throw`, or metres, edge to edge. */
export type StopAt = 'strike' | 'throw' | 1 | 2 | 3 | 5 | 8;

export const STOP_DISTANCES = [1, 2, 3, 5, 8] as const satisfies readonly StopAt[];

/** The gap left, as a share of a reach or range: inside it, so rounding or a small shift doesn't put the creature out of it. */
const STOP_SHARE = 0.9;

const ROUNDING = 1e-6;

/** Gaps to a creature, edge to edge, in metres. */
export interface Keep {
  /** Where a walk up to it ends. */
  gap: number;
  /** No walk is needed from this near. */
  enough: number;
}

function inside(reach: number): Keep {
  return { gap: STOP_SHARE * reach, enough: reach };
}

/** Where `mover` stops for `stopAt`; `range` is how far it throws, undefined when it can't or that isn't known yet. */
export function keepOf(mover: Resource, stopAt: StopAt, range: number | undefined): Keep {
  if (typeof stopAt === 'number') return { gap: stopAt, enough: stopAt + ROUNDING };
  return inside((stopAt === 'throw' ? range : undefined) ?? strikeReach(mover));
}

/** Whether `mover` is where `keep` wants it, with no wall between. */
export function isNear(
  mover: Resource,
  target: Resource,
  keep: Keep,
  view: ReadonlyMap<string, Resource>,
): boolean {
  return gapBetween(mover, target) <= keep.enough && !wallBetween(mover, target, view);
}
