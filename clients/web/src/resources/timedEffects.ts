// What works on a creature for a while (`docs/creatures.md` "Timed effects"), as its resource says it.
import { field, numberField } from './fields.ts';

/** An effect that works until game time `until`. */
export interface TimedEffect {
  name: string;
  until: number;
  /** What it changes, and by how much. */
  changes: Change[];
}

export interface Change {
  /** Which of the creature's numbers: `speed`, `evasion`, … */
  capacity: string;
  amount: number;
}

/** A `changes` object, in its order. */
export function changesOf(holder: unknown): Change[] {
  return Object.entries(field<object>(holder, 'changes') ?? {}).flatMap(([capacity, amount]) =>
    typeof amount === 'number' ? [{ capacity, amount }] : [],
  );
}

function read(each: unknown): TimedEffect[] {
  const name = field<unknown>(each, 'name');
  const until = numberField(each, 'until');
  if (typeof name !== 'string' || until === undefined) return [];
  return [{ name, until, changes: changesOf(each) }];
}

/** The effects at work on `entity` at game time `time`: one that has ended may still be listed, and does nothing. */
export function workingOn(entity: unknown, time: number | undefined): TimedEffect[] {
  const listed = field<unknown>(entity, 'timedEffects');
  if (!Array.isArray(listed) || time === undefined) return [];
  return listed.flatMap((each: unknown) => read(each)).filter((effect) => time < effect.until);
}

/** `entity[key]` as it is at `time`: what works on its `speed` or its `vision` multiplies it. */
export function numberAt(
  entity: unknown,
  key: 'speed' | 'vision',
  time: number | undefined,
): number | undefined {
  const own = numberField(entity, key);
  if (own === undefined) return undefined;
  return workingOn(entity, time)
    .flatMap((effect) => effect.changes)
    .filter((change) => change.capacity === key)
    .reduce((number, change) => number * change.amount, own);
}
