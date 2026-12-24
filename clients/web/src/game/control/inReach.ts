// What the entity can strike, and the stairs it can take, from where it stands. The server decides; these are its rules
// (`docs/action-types.md`, `strike` and `traverse`) read from what the view holds, so the bar offers what will be taken.
import { positionOf } from '../../components/shapes.ts';
import type { Resource } from '../../resources/cache.ts';
import { field } from '../../resources/fields.ts';

/** The reach of a bare fist, for an entity with no weapon of its own (`docs/resources.md`, "Weapons"). */
const FIST_REACH = 0.3;

/** How close stairs must be, centre to centre. */
export const STAIRS_REACH = 1;

export interface InReach {
  entity: Resource;
  /** Metres: edge to edge for a target, centre to centre for stairs. */
  distance: number;
}

function numberIn(value: unknown, key: string): number | undefined {
  const found = field<unknown>(value, key);
  return typeof found === 'number' ? found : undefined;
}

/** How far the entity strikes, edge to edge: its wielded weapon's reach, else its natural one's. */
export function strikeReach(entity: Resource): number {
  return (
    numberIn(field(entity.wielding, 'weapon'), 'reach') ??
    numberIn(entity.naturalWeapon, 'reach') ??
    FIST_REACH
  );
}

function distanceBetween(one: Resource, other: Resource): number {
  const from = positionOf(one);
  const to = positionOf(other);
  return from && to ? Math.hypot(from.x - to.x, from.y - to.y) : Infinity;
}

/** Those of `measured` within `reach`, nearest first. */
function nearest(measured: InReach[], reach: number): InReach[] {
  return measured
    .filter(({ distance }) => distance <= reach)
    .sort((one, other) => one.distance - other.distance);
}

function canBeStruck(entity: Resource): boolean {
  return entity.resourceKind === 'entity' && entity.damageable === true && isRound(entity);
}

function isRound(entity: Resource): boolean {
  return typeof entity.radius === 'number';
}

/** What `striker` can strike from where it stands, nearest first. */
export function targetsInReach(striker: Resource, view: ReadonlyMap<string, Resource>): InReach[] {
  const own = numberIn(striker, 'radius') ?? 0;
  const targets = [...view.values()]
    .filter((entity) => entity.id !== striker.id && canBeStruck(entity))
    .map((entity) => ({
      entity,
      distance: distanceBetween(striker, entity) - own - (numberIn(entity, 'radius') ?? 0),
    }));
  return nearest(targets, strikeReach(striker));
}

/** Stairs up that lead nowhere (the first floor's) can't be taken; stairs down always can. */
function leadsSomewhere(entity: Resource): boolean {
  if (entity.prototype === 'stairs-down') return true;
  return entity.prototype === 'stairs-up' && typeof entity.to === 'string';
}

/** The nearest stairs `traveller` can take from where it stands. */
export function stairsInReach(
  traveller: Resource,
  view: ReadonlyMap<string, Resource>,
): Resource | undefined {
  const stairs = [...view.values()]
    .filter((entity) => leadsSomewhere(entity))
    .map((entity) => ({ entity, distance: distanceBetween(traveller, entity) }));
  return nearest(stairs, STAIRS_REACH)[0]?.entity;
}
