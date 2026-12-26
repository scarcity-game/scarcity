// What works on a creature for a while (`docs/creatures.md` "Timed effects"), as its resource says it.
import { field, numberField } from './fields.ts';

/** An effect at work. */
export interface TimedEffect {
  name: string;
  /** The "(10)" of dodging (10); a kind without levels has none. */
  level?: number | undefined;
  /** What it changes, and by how much. */
  changes: Change[];
  /** What uses it up, and how much of it is left; one that isn't used up has none. */
  uses?: { use: string; left: number } | undefined;
  /** The game time it ends at; one that works until the creature is whole has none. */
  until?: number | undefined;
}

export interface Change {
  /** Which of the creature's numbers: `speed`, `strength`, … */
  capacity: string;
  amount: number;
}

/** A `changes` object, in its order. */
export function changesOf(holder: unknown): Change[] {
  return Object.entries(field<object>(holder, 'changes') ?? {}).flatMap(([capacity, amount]) =>
    typeof amount === 'number' ? [{ capacity, amount }] : [],
  );
}

function usesOf(holder: unknown): TimedEffect['uses'] {
  const uses = field<unknown>(holder, 'uses');
  const use = field<unknown>(uses, 'use');
  const left = numberField(uses, 'left');
  return typeof use === 'string' && left !== undefined ? { use, left } : undefined;
}

/** One entry of `timedEffects`, or the one a log entry tells of; null for what isn't one. */
export function readEffect(each: unknown): TimedEffect | null {
  const name = field<unknown>(each, 'name');
  if (typeof name !== 'string') return null;
  return {
    name,
    level: numberField(each, 'level'),
    changes: changesOf(each),
    uses: usesOf(each),
    until: numberField(field<unknown>(each, 'span'), 'until'),
  };
}

/** The effects at work on `entity` at game time `time`: one that has ended may still be listed, and does nothing. */
export function workingOn(entity: unknown, time: number | undefined): TimedEffect[] {
  const listed = field<unknown>(entity, 'timedEffects');
  if (!Array.isArray(listed) || time === undefined) return [];
  return listed
    .flatMap((each: unknown) => readEffect(each) ?? [])
    .filter(({ until }) => until === undefined || time < until);
}

/** How much of `use` is left to `entity` at `time`, such as the hp a shell still takes for it. */
export function leftOf(entity: unknown, use: string, time: number | undefined): number {
  return workingOn(entity, time).reduce(
    (sum, { uses }) => sum + (uses?.use === use ? uses.left : 0),
    0,
  );
}

/**
 * `entity[key]` as it is at `time`: of what multiplies its `speed` or its `vision` only the strongest counts, and the
 * strongest that lowers it.
 */
export function numberAt(
  entity: unknown,
  key: 'speed' | 'vision',
  time: number | undefined,
): number | undefined {
  const own = numberField(entity, key);
  if (own === undefined) return undefined;
  const amounts = workingOn(entity, time)
    .flatMap((effect) => effect.changes)
    .filter((change) => change.capacity === key)
    .map((change) => change.amount);
  return own * Math.max(1, ...amounts) * Math.min(1, ...amounts);
}
