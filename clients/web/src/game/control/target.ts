// The one creature that strikes, throws and bashes are aimed at.
import { isRemembered, type Resource } from '../../resources/cache.ts';
import { metresBetween } from '../../inspector/childOrder.ts';

const CREATURES: readonly unknown[] = ['mob', 'npc', 'player'];

/** What can be a target: the other creatures in sight, nearest first. */
export function targetsOf(own: Resource, view: ReadonlyMap<string, Resource>): Resource[] {
  function far(creature: Resource): number {
    return metresBetween(own, creature) ?? Infinity;
  }
  return [...view.values()]
    .filter(({ entityKind, damageable }) => CREATURES.includes(entityKind) && damageable === true)
    .filter((creature) => creature.id !== own.id && !isRemembered(creature))
    .sort((one, other) => far(one) - far(other));
}

/** The one selected, else the nearest. */
export function targetOf(
  targets: readonly Resource[],
  selectedId: string | null,
): Resource | undefined {
  return targets.find(({ id }) => id === selectedId) ?? targets[0];
}

/** The one after `target`, further away; after the last the nearest. */
export function nextTarget(
  targets: readonly Resource[],
  target: Resource | undefined,
): Resource | undefined {
  const at = targets.findIndex(({ id }) => id === target?.id);
  return targets[(at + 1) % targets.length];
}
