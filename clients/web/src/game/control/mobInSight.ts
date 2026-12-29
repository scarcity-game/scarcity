import { entityPoint } from '../../components/shapes.ts';
import { perceives, wallsOf } from '../../log/sight.ts';
import { isRemembered, type Resource } from '../../resources/cache.ts';
import { apart } from './steps.ts';

/** A mob as it is now, not as it was last seen. */
function isMob(resource: Resource): boolean {
  return (
    resource.resourceKind === 'entity' && resource.entityKind === 'mob' && !isRemembered(resource)
  );
}

/** The mobs `viewer` sees or feels at game time `time`, nearest first; players and npcs don't count. */
export function mobsInSight(
  viewer: Resource,
  view: ReadonlyMap<string, Resource>,
  time: number | undefined,
): Resource[] {
  const from = entityPoint(viewer);
  const mobs = [...view.values()].filter((resource) => isMob(resource));
  if (!from || mobs.length === 0) return [];
  const walls = wallsOf(view);
  return mobs
    .filter((mob) => perceives(viewer, mob, walls, time))
    .map((mob) => ({ mob, distance: apart(from, entityPoint(mob) ?? from) }))
    .sort((one, other) => one.distance - other.distance)
    .map(({ mob }) => mob);
}
