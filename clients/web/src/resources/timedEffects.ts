// What works on a creature, as its resource says it: for a while (`docs/creatures.md` "Timed effects"), or for as long
// as it wears something enchanted (`docs/items.md` "Enchantments").
import { field, numberField } from './fields.ts';

/** An effect at work. */
export interface TimedEffect {
  name: string;
  /** The "(10)" of dodging (10); a kind without levels has none. */
  level?: number | undefined;
  /** What it changes, and by how much. */
  changes: Change[];
  /** The levels it adds to each skill. */
  skills?: Change[];
  /** What uses it up, how much of it is left, and the most there is of one that comes back; else none. */
  uses?: { use: string; left: number; most?: number } | undefined;
  /** The game time it ends at; one that works until the creature is whole has none. */
  until?: number | undefined;
  /** An enchantment, which has no end: the id of the item it comes from, or `own` for a mob's own. */
  worn?: string | undefined;
}

export interface Change {
  /** Which of the creature's numbers: `speed`, `strength`, … */
  capacity: string;
  amount: number;
}

/** A `changes` object, or another such as `skills`, in its order. */
export function changesOf(holder: unknown, key = 'changes'): Change[] {
  return Object.entries(field<object>(holder, key) ?? {}).flatMap(([capacity, amount]) =>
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
    skills: changesOf(each, 'skills'),
    uses: usesOf(each),
    until: numberField(field<unknown>(each, 'span'), 'until'),
  };
}

/** An `Amount`, for one with `maxHp`. */
function amountOf(amount: unknown, maxHp: number): number {
  return Math.max(numberField(amount, 'flat') ?? 0, (numberField(amount, 'share') ?? 0) * maxHp);
}

/** A little more than rounding takes off a whole use. */
const ROUNDING = 1e-9;

/** What is left at `time` of an enchantment that fills up again: whole uses only, but for the hp of a shell. */
function chargeOf(worn: unknown, maxHp: number, time: number): TimedEffect['uses'] {
  const charges = field<unknown>(field(worn, 'enchantment'), 'charges');
  const use = field<unknown>(charges, 'use');
  if (typeof use !== 'string') return undefined;
  const charge = field<unknown>(worn, 'charge');
  const filled =
    Math.max(0, time - (numberField(charge, 'at') ?? time)) / (numberField(charges, 'refill') ?? 1);
  const most = amountOf(field(charges, 'amount'), maxHp);
  const left = Math.min(1, (numberField(charge, 'share') ?? 0) + filled) * most;
  return { use, left: use === 'absorb' ? left : Math.floor(left + ROUNDING), most };
}

/** One entry of `enchantments`, as it works at `time`. */
function readWorn(worn: unknown, maxHp: number, time: number): TimedEffect | null {
  const enchantment = field<unknown>(worn, 'enchantment');
  const effect = readEffect(enchantment);
  const item = field<unknown>(worn, 'item');
  if (effect === null) return null;
  const mending = field<unknown>(enchantment, 'mending');
  const changes =
    mending === undefined
      ? effect.changes
      : [...effect.changes, { capacity: 'mending', amount: amountOf(mending, maxHp) }];
  const uses = chargeOf(worn, maxHp, time);
  // A mob's own comes in one strength.
  return typeof item === 'string'
    ? { ...effect, changes, uses, worn: item }
    : { ...effect, changes, uses, worn: 'own', level: undefined };
}

function listOf(entity: unknown, key: string): unknown[] {
  const listed = field<unknown>(entity, key);
  return Array.isArray(listed) ? listed : [];
}

/** The effects at work on `entity` at game time `time`: one that has ended may still be listed, and does nothing. */
export function workingOn(entity: unknown, time: number | undefined): TimedEffect[] {
  if (time === undefined) return [];
  const maxHp = numberField(entity, 'maxHp') ?? 0;
  return [
    ...listOf(entity, 'timedEffects')
      .flatMap((each) => readEffect(each) ?? [])
      .filter(({ until }) => until === undefined || time < until),
    ...listOf(entity, 'enchantments').flatMap((worn) => readWorn(worn, maxHp, time) ?? []),
  ];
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
