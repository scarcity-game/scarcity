import { field } from '../resources/fields.ts';
import type { Resource } from '../resources/cache.ts';
import type { Worn } from './manifest.ts';

/** What a stash is drawn as: the look of its most interesting item, and whether there is another. */
export interface StashLook {
  item: Worn;
  more: boolean;
}

export function isStash(resource: Resource): boolean {
  return resource.prototype === 'stash';
}

/** The look the game writes on an item (docs/creatures.md, "Appearance"); undefined when it has none. */
export function itemLookOf(item: Resource): Worn | undefined {
  const look = field<Worn>(item, 'look');
  return typeof look?.overlay === 'string' ? look : undefined;
}

/**
 * How much a player wants to know that it is there: what makes them better for good, then masterwork and fine
 * gear, any other potion, common gear, crude gear, and last what is only its mass.
 */
function interestOf(item: Resource): number {
  const effect = field<string>(item.draught, 'effect');
  if (effect?.startsWith('gain-')) return 6;
  if (item.quality === 'masterwork') return 5;
  if (item.quality === 'fine') return 4;
  if (effect !== undefined) return 3;
  if (!Array.isArray(item.slots)) return 0;
  return item.quality === 'crude' ? 1 : 2;
}

/** The more interesting first; of like ones the heavier, and then always the same one. */
function byInterest(one: Resource, two: Resource): number {
  return (
    interestOf(two) - interestOf(one) ||
    Number(two.mass) - Number(one.mass) ||
    one.id.localeCompare(two.id)
  );
}

/** What `stash` shows of its items; undefined for anything else, and while none with a look is known. */
export function stashLookOf(
  stash: Resource,
  resources: ReadonlyMap<string, Resource> | undefined,
): StashLook | undefined {
  if (!isStash(stash)) return undefined;
  const [best] = stash.children
    .map((id) => resources?.get(id))
    .filter((item): item is Resource => item !== undefined && itemLookOf(item) !== undefined)
    .sort(byInterest);
  const item = best && itemLookOf(best);
  return item && { item, more: stash.children.length > 1 };
}
