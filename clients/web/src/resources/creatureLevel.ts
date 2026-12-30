import { wholeLevel } from '../format/units.ts';
import type { Resource, ResourceBody } from './cache.ts';
import { finiteNumber } from './fields.ts';
import { resourceName } from './resourceName.ts';

/** "level 5", for a creature that says so; else empty. */
export function levelText(resource: ResourceBody): string {
  const level = finiteNumber(resource.level);
  return level === undefined ? '' : `level ${wholeLevel(level)}`;
}

/** "goblin, level 2"; the name alone for what has no level. */
export function nameWithLevel(
  resource: ResourceBody,
  known?: ReadonlyMap<string, Resource>,
): string {
  return [resourceName(resource, known), levelText(resource)]
    .filter((part) => part !== '')
    .join(', ');
}
