import { useMemo } from 'react';
import { positionOf, type Point } from '../../components/shapes.ts';
import type { Resource } from '../../resources/cache.ts';
import { upTo, type Goal } from './approach.ts';
import { canStrike } from './inReach.ts';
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
  return aim && positionOf(aim);
}

/** How the server is asked: whether it may be now, and how long the goal has to stay put first (ms). */
interface Asking {
  now: boolean;
  delay: number;
}

/** The way for the user's `entity` to `goal` (null: none wanted), up to where it can strike a creature. */
export function useCourse(
  entity: Resource | undefined,
  goal: Goal | null,
  view: View,
  asking: Asking,
): Course {
  const aim = creatureOf(goal, view);
  const near = useMemo(
    () => entity !== undefined && aim !== null && canStrike(entity, aim, view),
    [entity, aim, view],
  );
  const answer = useWay(entity, asking.now && !near ? placeOf(goal, aim) : null, asking.delay);
  const planned = answer?.way && answer.way.legs;
  const legs = useMemo(() => {
    if (near) return [];
    return planned && aim && entity ? upTo(entity, aim, planned, view) : planned;
  }, [near, planned, aim, entity, view]);
  return { legs, aim, error: answer?.error ?? null, lost: isLost(goal, aim) };
}
