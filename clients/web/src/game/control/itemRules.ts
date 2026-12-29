// What the panels read off an entity and its items (`docs/items.md`, items): slot names, and what is worn. What can be
// done with an item is the server's to say (`choices.ts`).
import type { Resource } from '../../resources/cache.ts';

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

/** The entity's item children that the view holds, in its order. */
export function carriedItems(entity: Resource, view: ReadonlyMap<string, Resource>): Resource[] {
  return entity.children
    .map((id) => view.get(id))
    .filter((resource): resource is Resource => resource?.resourceKind === 'item');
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
