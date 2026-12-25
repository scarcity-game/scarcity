import { useCallback, useEffect, useState } from 'react';
import type { Resource } from '../../resources/cache.ts';
import { useClearAfter } from '../useWait.ts';
import type { Goal } from './approach.ts';
import type { StepPost } from './useStepPost.ts';
import { hpOf, judge, type Situation, type Walk } from './walk.ts';

/** The walk under way, and why the last one stopped, for a while. */
export function useWalk() {
  const [walk, setWalk] = useState<Walk | null>(null);
  const [stopped, setStopped] = useState<string | null>(null);
  const clear = useCallback(() => setStopped(null), []);
  useClearAfter(stopped, clear);
  function start(entity: Resource, goal: Goal) {
    setStopped(null);
    setWalk({ entity: entity.id, goal, hp: hpOf(entity), heading: null, legs: [] });
  }
  function end(why: string | null) {
    setWalk(null);
    setStopped(why);
  }
  return { walk, setWalk, stopped, start, end };
}

export type Walking = ReturnType<typeof useWalk>;

/** Takes the walk's next step, or ends it, as soon as a render brings what it waits for. */
export function useWalkOn(walking: Walking, situation: Situation, step: StepPost): void {
  const { walk, setWalk, end } = walking;
  useEffect(() => {
    if (walk === null) return;
    const verdict = judge(walk, situation);
    if (verdict.kind === 'stop') end(verdict.why);
    if (verdict.kind !== 'step') return;
    // A refusal is shown as the step's own error. A walk begun since isn't its business.
    function refused() {
      setWalk((now) => (now?.goal === walk?.goal ? null : now));
    }
    if (!step.post(verdict.to, refused)) return;
    const { own, course } = situation;
    setWalk({
      ...walk,
      hp: own?.entity && hpOf(own.entity),
      heading: verdict.to,
      legs: course.legs ?? [],
    });
  });
}
