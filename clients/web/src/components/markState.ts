import { isRemembered, type Resource } from '../resources/cache.ts';

/** What a mark's group says of its resource: picked, and only remembered (dimmed by room.css). */
export function markState(resource: Resource, selected: boolean) {
  return {
    'aria-pressed': selected,
    'data-selected': selected ? 'true' : undefined,
    'data-remembered': isRemembered(resource) ? 'true' : undefined,
  };
}
