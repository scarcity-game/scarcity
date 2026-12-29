// What the mocked server says an entity could do (`docs/actions.md`, "Options"), from the fixtures: near enough for a
// picture, with no walls.
import { field, listField, numberField, pointOf } from '../src/resources/fields.ts';

/** As much of a resource as this reads. */
export interface Resource {
  id: string;
  children: string[];
  [key: string]: unknown;
}

interface Option {
  type: string;
  params: Record<string, unknown>;
  distance?: number;
  reach?: number;
  refusal?: string;
}

const FIST = 0.3;
const PEBBLE_RANGE = 13.42;
const DAGGER_RANGE = 4;

function centresApart(one: Resource, other: Resource): number {
  const from = pointOf(one.position);
  const to = pointOf(other.position);
  return from && to ? Math.hypot(from.x - to.x, from.y - to.y) : Infinity;
}

function aimed(type: string, params: Record<string, unknown>, distance: number, reach: number) {
  const refusal = distance > reach ? { refusal: 'too-far' } : {};
  return { type, params, distance, reach, ...refusal };
}

function attacks(self: Resource, target: Resource, carried: readonly Resource[]): Option[] {
  const radii = (numberField(self, 'radius') ?? 0) + (numberField(target, 'radius') ?? 0);
  const gap = centresApart(self, target) - radii;
  const reach = numberField(field(self.wielding, 'weapon'), 'reach') ?? FIST;
  const throws = carried
    .filter((item) => item.throwable === true)
    .map((item) => {
      const range = item.prototype === 'pebble' ? PEBBLE_RANGE : DAGGER_RANGE;
      return aimed('throw', { item: item.id, target: target.id }, gap, range);
    });
  return [aimed('strike', { target: target.id }, gap, reach), ...throws];
}

function handling(item: Resource): Option[] {
  const params = { item: item.id };
  const worn = item.equipped === true ? 'unequip' : 'equip';
  return [
    ...(item.draught === undefined ? [] : [{ type: 'drink', params }]),
    ...(listField(item, 'slots').length > 0 ? [{ type: worn, params }] : []),
    { type: 'drop', params },
  ];
}

/** The options of `self` among `others`, with `itemsOf` what each holds. */
export function optionsOf(
  self: Resource,
  others: readonly Resource[],
  itemsOf: (holder: Resource) => readonly Resource[],
): Option[] {
  const carried = itemsOf(self);
  const seen = others.filter((other) => other.id !== self.id && other.remembered !== true);
  const options = [
    ...seen
      .filter((other) => other.damageable === true)
      .flatMap((target) => attacks(self, target, carried)),
    ...carried.flatMap((item) => handling(item)),
    ...seen
      .filter((other) => other.prototype === 'stash')
      .flatMap((stash) =>
        itemsOf(stash).map(({ id }) =>
          aimed('pick-up', { item: id }, centresApart(self, stash), 1),
        ),
      ),
    ...seen
      .filter((other) => other.prototype === 'stairs-down')
      .map(({ id }, index, stairs) =>
        aimed('traverse', { stairs: id }, centresApart(self, stairs[index]!), 1),
      ),
  ];
  const own = listField(self, 'actions');
  return options.filter(({ type }) => type === 'drink' || own.includes(type));
}
