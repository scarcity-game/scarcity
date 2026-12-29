// A walk under way, and what the player is told when the server says it is over.
import type { GoResult, WalkEnd } from '../../api/way.ts';
import { indefinite } from '../../log/narrative.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';
import type { Goal } from './approach.ts';

export interface Walk {
  /** The character that walks. */
  entity: string;
  goal: Goal;
  /** The server's last answer; null before the first. */
  answer: GoResult | null;
}

/** Null: it got where it was to. */
const WHY: Readonly<Record<WalkEnd, string | null>> = {
  arrived: null,
  'one-step': null,
  'no-way': 'no known way there',
  blocked: 'something is in the way',
  gone: 'it is gone',
  'out-of-sight': 'it is out of sight',
  hurt: 'you were hurt',
  'mob-in-sight': 'a creature is in sight',
  'cut-short': 'the step was cut short',
};

/** Whom the walk is over for, if the view holds them, and what is said then. */
function naming({ goal, answer }: Walk, view: ReadonlyMap<string, Resource>): string | null {
  const mob = view.get(answer?.mob ?? '');
  if (mob) return `${indefinite(mob)} ${resourceName(mob)} is in sight`;
  const aim = 'creature' in goal ? view.get(goal.creature) : undefined;
  return aim && answer?.ended === 'out-of-sight' ? `${resourceName(aim)} is out of sight` : null;
}

/** Why `walk` is over; null when there is nothing to say. */
export function whyOver(walk: Walk, view: ReadonlyMap<string, Resource>): string | null {
  const ended = walk.answer?.ended;
  return ended ? (naming(walk, view) ?? WHY[ended]) : null;
}
