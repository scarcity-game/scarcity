import { useCallback, useEffect, useState } from 'react';
import type { Destination, GoResult } from '../../api/way.ts';
import type { Resource } from '../../resources/cache.ts';
import { useClearAfter } from '../useWait.ts';
import type { Goal } from './approach.ts';
import type { StepPost } from './useStepPost.ts';
import { whyOver, type Walk } from './walk.ts';

/** All that decides when the walk's next step is asked for. */
export interface Situation {
  entity: Resource | undefined;
  view: ReadonlyMap<string, Resource>;
  /** The view holds everything the last advance did. */
  isCurrent: boolean;
  /** It is the entity's turn, too, and the map is at most playing the last advance: the next comes meanwhile. */
  ready: boolean;
  destination: Destination | null;
}

/** The walk under way, and why the last one stopped, for a while. */
export function useWalk() {
  const [walk, setWalk] = useState<Walk | null>(null);
  const [stopped, setStopped] = useState<string | null>(null);
  const clear = useCallback(() => setStopped(null), []);
  useClearAfter(stopped, clear);
  function start(entity: Resource, goal: Goal) {
    setStopped(null);
    setWalk({ entity: entity.id, goal, answer: null });
  }
  function end(why: string | null) {
    setWalk(null);
    setStopped(why);
  }
  return { walk, setWalk, stopped, start, end };
}

export type Walking = ReturnType<typeof useWalk>;

/** Whether `walk` is over, and what there is to say of it; null while it goes on. */
function endOf(walk: Walk, { entity, view, isCurrent }: Situation): { why: string | null } | null {
  if (entity?.id !== walk.entity) return { why: null };
  const isOver = walk.answer?.more === false && isCurrent;
  return isOver ? { why: whyOver(walk, view) } : null;
}

/** Asks for the walk's next step while there is more, or ends it, as soon as a render brings what it waits for. */
export function useWalkOn(walking: Walking, situation: Situation, step: StepPost): void {
  const { walk, setWalk, end } = walking;
  useEffect(() => {
    if (walk === null) return;
    const over = endOf(walk, situation);
    if (over) return end(over.why);
    // A refusal is shown as the step's own error. A walk begun since isn't the answer's business.
    function answered(answer: GoResult | null) {
      setWalk((now) => (now?.goal === walk?.goal ? answer && { ...walk!, answer } : now));
    }
    const { ready, destination } = situation;
    if (ready && destination && walk.answer?.more !== false) step.go(destination, answered);
  });
}
