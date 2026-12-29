// What the panels read off an entity and its items (`docs/items.md`, items): slot names,
// equipped, and which stash items are within reach. The server decides what is valid; the client
// only decides which buttons to offer.
import { entityPoint } from '../../components/shapes.ts';
import type { Point } from '../../resources/fields.ts';
import { isRemembered, type Resource } from '../../resources/cache.ts';

/** The slot names in their canonical order, with the labels shown. */
export const SLOT_LABELS: Readonly<Record<string, string>> = {
  'hand.main': 'Main hand',
  'hand.off': 'Off hand',
  head: 'Head',
  neck: 'Neck',
  body: 'Body',
  cloak: 'Cloak',
  bracelet: 'Bracelet',
  ring: 'Ring',
  hands: 'Hands',
  legs: 'Legs',
  boots: 'Boots',
  barding: 'Barding',
};

/** How far (centre to centre, metres) an item may lie from the entity to be picked up. */
export const PICK_UP_REACH = 1.0;

export function slotLabel(slot: string): string {
  return SLOT_LABELS[slot] ?? slot;
}

/** A list-of-text key of a resource (`slots`, `actions`); anything else reads as empty. */
export function textList(resource: Resource, key: string): string[] {
  const value = resource[key];
  return Array.isArray(value)
    ? value.filter((entry): entry is string => typeof entry === 'string')
    : [];
}

export function isEquipped(item: Resource): boolean {
  return item.equipped === true;
}

/** The item can be equipped now: it has slots, the entity has them all, and it isn't worn. */
export function canEquip(item: Resource, entity: Resource): boolean {
  const slots = textList(item, 'slots');
  const own = textList(entity, 'slots');
  return slots.length > 0 && slots.every((slot) => own.includes(slot)) && !isEquipped(item);
}

/** The entity's item children that the view holds, in its order. */
export function carriedItems(entity: Resource, view: ReadonlyMap<string, Resource>): Resource[] {
  return entity.children
    .map((id) => view.get(id))
    .filter((resource): resource is Resource => resource?.resourceKind === 'item');
}

/** What the entity carries that can be thrown. */
export function throwableItems(entity: Resource, view: ReadonlyMap<string, Resource>): Resource[] {
  return carriedItems(entity, view).filter((item) => item.throwable === true);
}

/** Whether `stash` is a stash in sight whose centre is within reach of the point `here`. */
function inReach(stash: Resource, here: Point): boolean {
  const there = stash.prototype === 'stash' && !isRemembered(stash) ? entityPoint(stash) : null;
  return there !== null && Math.hypot(there.x - here.x, there.y - here.y) <= PICK_UP_REACH;
}

/** The items of stashes (`prototype: "stash"`) of the view whose centre is within reach of the entity's. */
export function groundItems(entity: Resource, view: ReadonlyMap<string, Resource>): Resource[] {
  const here = entityPoint(entity);
  if (here === null) return [];
  return [...view.values()]
    .filter((stash) => inReach(stash, here))
    .flatMap((stash) => carriedItems(stash, view));
}

/** The entity's slots in canonical order (names the table doesn't know go last, in their order). */
export function slotsOf(entity: Resource): string[] {
  const order = Object.keys(SLOT_LABELS);
  function rank(slot: string) {
    return order.includes(slot) ? order.indexOf(slot) : order.length;
  }
  return textList(entity, 'slots').sort((left, right) => rank(left) - rank(right));
}

/** The carried item that fills `slot`, if any. */
export function filling(slot: string, carried: Resource[]): Resource | undefined {
  return carried.find((item) => isEquipped(item) && textList(item, 'slots').includes(slot));
}
