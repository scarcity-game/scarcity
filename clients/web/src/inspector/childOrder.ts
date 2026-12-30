import { field, numberField } from '../resources/fields.ts';
import type { Resource } from '../resources/cache.ts';
import { resourceName } from '../resources/resourceName.ts';

export const CHILD_ORDERS = [
  { value: 'kind', label: 'kind' },
  { value: 'name', label: 'name' },
  { value: 'nearest', label: 'distance' },
] as const;

export type ChildOrder = (typeof CHILD_ORDERS)[number]['value'];

/** What a player looks for first, first: who is there, what lies there, the ways out, the rest. */
const PROTOTYPE_RANKS: Readonly<Record<string, number>> = {
  stash: 3,
  'stairs-down': 4,
  'stairs-up': 5,
};
const KIND_RANKS: Readonly<Record<string, number>> = { player: 0, npc: 1, mob: 2 };
const REST = 6;

function rankOf(child: Resource): number {
  return KIND_RANKS[String(child.entityKind)] ?? PROTOTYPE_RANKS[String(child.prototype)] ?? REST;
}

export function isWall(child: Resource): boolean {
  return child.prototype === 'wall';
}

/** The fixed things that are more than part of the place: a player uses them, or they tell what happened there. */
const NOTABLE: ReadonlySet<string> = new Set([
  'stash',
  'stairs-down',
  'stairs-up',
  'den',
  'corpse',
  'rotten-corpse',
  'bones',
]);

/** Whether it is only part of the place: a wall, a lamp, a bloodstain. */
export function isFixture(child: Resource): boolean {
  return child.entityKind === 'fixed' && !NOTABLE.has(String(child.prototype));
}

/** Metres between the edges of two entities, 0 when they touch; null when either has no position. */
export function metresBetween(one: Resource, other: Resource): number | null {
  const [from, to] = [field(one, 'position'), field(other, 'position')];
  const dx = (numberField(from, 'x') ?? NaN) - (numberField(to, 'x') ?? NaN);
  const dy = (numberField(from, 'y') ?? NaN) - (numberField(to, 'y') ?? NaN);
  const radii = (numberField(one, 'radius') ?? 0) + (numberField(other, 'radius') ?? 0);
  const metres = Math.hypot(dx, dy) - radii;
  return Number.isNaN(metres) ? null : Math.max(0, metres);
}

/**
 * `children` in `order`, like ones by name and then by distance from `own`, the user's entity. By distance there is
 * no order without one: then it is by kind.
 */
export function ordered(
  children: readonly Resource[],
  order: ChildOrder,
  own: Resource | undefined,
  known: ReadonlyMap<string, Resource>,
): Resource[] {
  const keyed = children.map((child) => ({
    child,
    rank: rankOf(child),
    name: resourceName(child, known),
    metres: (own && metresBetween(own, child)) ?? Infinity,
  }));
  type Keyed = (typeof keyed)[number];
  const by = {
    kind: (one: Keyed, two: Keyed) => one.rank - two.rank,
    name: (one: Keyed, two: Keyed) => one.name.localeCompare(two.name),
    // Both without a position: neither is nearer (Infinity - Infinity is not a number).
    nearest: (one: Keyed, two: Keyed) => (one.metres === two.metres ? 0 : one.metres - two.metres),
  };
  const first = order === 'nearest' && own === undefined ? by.kind : by[order];
  return keyed
    .sort(
      (one, two) =>
        first(one, two) || by.kind(one, two) || by.name(one, two) || by.nearest(one, two),
    )
    .map(({ child }) => child);
}
