import { useMemo } from 'react';
import { entityPoint } from '../../components/shapes.ts';
import type { Point } from '../../resources/fields.ts';
import type { Resource } from '../../resources/cache.ts';
import { upTo, type Goal } from './approach.ts';
import { gapBetween } from './inReach.ts';
import { isNear, type Keep } from './stopAt.ts';
import { useStopAt } from './useStopAt.ts';
import { useWay } from './useWay.ts';
import type { Course } from './walk.ts';

type View = ReadonlyMap<string, Resource>;

function creatureOf(goal: Goal | null, view: View): Resource | null {
  return goal && 'creature' in goal ? (view.get(goal.creature) ?? null) : null;
}

/** The creature to go up to isn't there any more. */
function isLost(goal: Goal | null, aim: Resource | null): boolean {
  return goal !== null && 'creature' in goal && aim === null;
}

function placeOf(goal: Goal | null, aim: Resource | null): Point | null {
  if (goal && 'point' in goal) return goal.point;
  return aim && entityPoint(aim);
}

/** How the server is asked: whether it may be now, and how long the goal has to stay put first (ms). */
interface Asking {
  now: boolean;
  delay: number;
}

/** The user's entity on its way up to a creature, and where it is to stop. */
interface Approach {
  entity: Resource;
  aim: Resource;
  keep: Keep;
}

function useApproach(entity: Resource | undefined, aim: Resource | null, view: View) {
  const keep = useStopAt(entity, aim, view);
  return useMemo(
    (): Approach | null => (entity && aim && keep ? { entity, aim, keep } : null),
    [entity, aim, keep],
  );
}

function spareOf({ entity, aim, keep }: Approach): number {
  return gapBetween(entity, aim) - keep.gap;
}

/** The way for the user's `entity` to `goal` (null: none wanted), up to where the user wants to stop from a creature. */
export function useCourse(
  entity: Resource | undefined,
  goal: Goal | null,
  view: View,
  asking: Asking,
): Course {
  const aim = creatureOf(goal, view);
  const approach = useApproach(entity, aim, view);
  const near = useMemo(
    () => approach !== null && isNear(approach.entity, approach.aim, approach.keep, view),
    [approach, view],
  );
  const answer = useWay(entity, asking.now && !near ? placeOf(goal, aim) : null, asking.delay);
  const planned = answer?.way && answer.way.legs;
  const legs = useMemo(() => {
    if (near) return [];
    if (!planned || !approach) return planned;
    return upTo(approach.entity, approach.aim, { legs: planned, gap: approach.keep.gap }, view);
  }, [near, planned, approach, view]);
  const spare = approach && spareOf(approach);
  return { legs, aim, spare, error: answer?.error ?? null, lost: isLost(goal, aim) };
}
