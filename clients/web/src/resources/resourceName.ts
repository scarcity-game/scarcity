import { formatNumber } from '../format/units.ts';
import type { Resource, ResourceBody } from './cache.ts';

/** The resources known, by id. */
type Known = ReadonlyMap<string, Resource>;

/** The one item of a stash that holds no other. */
export function onlyItem(
  { prototype, children }: ResourceBody,
  known: Known,
): Resource | undefined {
  if (prototype !== 'stash' || !Array.isArray(children) || children.length !== 1) return undefined;
  return known.get(String(children[0]));
}

/** "pebble (12)" */
function itemName(item: Resource): string {
  const { count } = item;
  return typeof count === 'number' && count !== 1
    ? `${resourceName(item)} (${formatNumber(count)})`
    : resourceName(item);
}

/**
 * What a resource is called in lists and headings: its name, else its kind, else its id. With what is `known`, a stash
 * of one item is called what the item is.
 */
export function resourceName(resource: ResourceBody, known?: Known): string {
  const only = known && onlyItem(resource, known);
  if (only) return itemName(only);
  if (typeof resource.name === 'string' && resource.name !== '') return resource.name;
  if (typeof resource.prototype === 'string') return resource.prototype;
  if (resource.resourceKind === 'cell' && typeof resource.kind === 'string') {
    return `${resource.kind} cell`;
  }
  return resource.id;
}
