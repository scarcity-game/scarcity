// What the player is told when the server says that a walk or a rest is over.
import type { RestEnd, RestResult } from '../../api/rest.ts';
import type { WalkEnd } from '../../api/way.ts';
import { indefinite } from '../../log/narrative.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';

/** Null: it got what it was for. */
type Words<End extends string> = Readonly<Record<End, string | null>>;

const DISTURBED = { hurt: 'you were hurt', 'mob-in-sight': 'a creature is in sight' };

export const WALK_OVER: Words<WalkEnd> = {
  ...DISTURBED,
  arrived: null,
  'one-step': null,
  'no-way': 'no known way there',
  blocked: 'something is in the way',
  gone: 'it is gone',
  'out-of-sight': 'it is out of sight',
  'cut-short': 'the step was cut short',
  'nothing-left': 'nothing left to collect',
};

const REST_OVER: Words<RestEnd> = {
  ...DISTURBED,
  whole: null,
  'cut-short': 'something disturbed your rest',
};

/** "a goblin is in sight", if the view holds the `mob`. */
export function mobInSight(
  mob: string | undefined,
  view: ReadonlyMap<string, Resource>,
): string | null {
  const seen = view.get(mob ?? '');
  return seen ? `${indefinite(seen)} ${resourceName(seen)} is in sight` : null;
}

/** Why the rest that `answer` ended is over; null when there is nothing to say. */
export function whyRestOver(
  answer: RestResult,
  view: ReadonlyMap<string, Resource>,
): string | null {
  return answer.ended ? (mobInSight(answer.mob, view) ?? REST_OVER[answer.ended]) : null;
}
