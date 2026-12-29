// A walk under way, and what the player is told when the server says it is over.
import type { GoResult } from '../../api/way.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';
import type { Goal } from './approach.ts';
import { mobInSight, WALK_OVER } from './whyOver.ts';

export interface Walk {
  /** The character that walks. */
  entity: string;
  goal: Goal;
  /** The server's last answer; null before the first. */
  answer: GoResult | null;
}

/** Whom the walk is over for, if the view holds them, and what is said then. */
function naming({ goal, answer }: Walk, view: ReadonlyMap<string, Resource>): string | null {
  const mob = mobInSight(answer?.mob, view);
  if (mob) return mob;
  const aim = 'creature' in goal ? view.get(goal.creature) : undefined;
  return aim && answer?.ended === 'out-of-sight' ? `${resourceName(aim)} is out of sight` : null;
}

/** Why `walk` is over; null when there is nothing to say. */
export function whyOver(walk: Walk, view: ReadonlyMap<string, Resource>): string | null {
  const ended = walk.answer?.ended;
  return ended ? (naming(walk, view) ?? WALK_OVER[ended]) : null;
}
