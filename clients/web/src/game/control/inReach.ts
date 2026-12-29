// What the entity can strike, and the stairs it can take, from where it stands. The server decides; these are its rules
// (`docs/action-types.md`, `strike` and `traverse`) read from what the view holds, so the bar offers what will be taken.
import { polygonOf, entityPoint } from '../../components/shapes.ts';
import { isRemembered, type Resource } from '../../resources/cache.ts';
import { field, numberField, type Point } from '../../resources/fields.ts';

/** The reach of a bare fist, for an entity with no weapon of its own (`docs/items.md`, "Weapons"). */
const FIST_REACH = 0.3;

/** How close stairs must be, centre to centre. */
const STAIRS_REACH = 1;

export interface InReach {
  entity: Resource;
  /** Metres: edge to edge for a target, centre to centre for stairs. */
  distance: number;
}

/** How far the entity strikes, edge to edge: its wielded weapon's reach, else its natural one's. */
export function strikeReach(entity: Resource): number {
  return (
    numberField(field(entity.wielding, 'weapon'), 'reach') ??
    numberField(entity.naturalWeapon, 'reach') ??
    FIST_REACH
  );
}

function distanceBetween(one: Resource, other: Resource): number {
  const from = entityPoint(one);
  const to = entityPoint(other);
  return from && to ? Math.hypot(from.x - to.x, from.y - to.y) : Infinity;
}

/** Edge to edge, which is what a strike's reach is measured by; below 0 when they overlap. */
export function gapBetween(one: Resource, other: Resource): number {
  const radii = (numberField(one, 'radius') ?? 0) + (numberField(other, 'radius') ?? 0);
  return distanceBetween(one, other) - radii;
}

/** Those of `measured` within `reach`, nearest first. */
function nearest(measured: InReach[], reach: number): InReach[] {
  return measured
    .filter(({ distance }) => distance <= reach)
    .sort((one, other) => one.distance - other.distance);
}

export function canBeStruck(entity: Resource): boolean {
  if (entity.resourceKind !== 'entity' || isRemembered(entity)) return false;
  return entity.damageable === true && isRound(entity);
}

function isRound(entity: Resource): boolean {
  return typeof entity.radius === 'number';
}

/** Whether the segment from `from` to `to` passes through the convex, counter-clockwise `polygon`. */
export function crossesPolygon(from: Point, to: Point, polygon: Point[]): boolean {
  let enter = 0;
  let leave = 1;
  for (const [index, corner] of polygon.entries()) {
    const next = polygon[(index + 1) % polygon.length] ?? corner;
    const normal = { x: next.y - corner.y, y: corner.x - next.x };
    const outside = (from.x - corner.x) * normal.x + (from.y - corner.y) * normal.y;
    const along = (to.x - from.x) * normal.x + (to.y - from.y) * normal.y;
    if (along === 0 && outside >= 0) return false;
    if (along < 0) enter = Math.max(enter, -outside / along);
    if (along > 0) leave = Math.min(leave, -outside / along);
  }
  return enter < leave;
}

/** Whether the segment from `from` to `to` comes within `radius` of `centre`. */
function crossesCircle(from: Point, to: Point, centre: Point, radius: number): boolean {
  const way = { x: to.x - from.x, y: to.y - from.y };
  const length2 = way.x * way.x + way.y * way.y;
  const nearest = ((centre.x - from.x) * way.x + (centre.y - from.y) * way.y) / (length2 || 1);
  const share = Math.min(1, Math.max(0, nearest));
  return Math.hypot(from.x + share * way.x - centre.x, from.y + share * way.y - centre.y) < radius;
}

/** Whether `entity`, a wall or another fixed obstacle, is on the line from `from` to `to`. */
function blocks(
  entity: Resource,
  from: Point,
  to: Point,
  view: ReadonlyMap<string, Resource>,
): boolean {
  if (entity.entityKind !== 'fixed' || entity.overlap === true) return false;
  const polygon = polygonOf(entity, view);
  if (polygon) return crossesPolygon(from, to, polygon);
  const centre = entityPoint(entity);
  const radius = numberField(entity, 'radius');
  return centre !== null && radius !== undefined && crossesCircle(from, to, centre, radius);
}

/** Whether a wall is on the line between the centres of `one` and `other`. */
export function wallBetween(
  one: Resource,
  other: Resource,
  view: ReadonlyMap<string, Resource>,
): boolean {
  const from = entityPoint(one);
  const to = entityPoint(other);
  if (!from || !to) return false;
  return [...view.values()].some(
    (entity) => entity.id !== one.id && entity.id !== other.id && blocks(entity, from, to, view),
  );
}

/** Whether `striker` can strike `target` from where it stands. */
export function canStrike(
  striker: Resource,
  target: Resource,
  view: ReadonlyMap<string, Resource>,
): boolean {
  return gapBetween(striker, target) <= strikeReach(striker) && !wallBetween(striker, target, view);
}

/** What `striker` can strike from where it stands, nearest first. */
export function targetsInReach(striker: Resource, view: ReadonlyMap<string, Resource>): InReach[] {
  return targets(striker, view, strikeReach(striker));
}

/** What `thrower` can throw at, if it is in range (the server says: `ThrowOdds`), nearest first. */
export function targetsInSight(thrower: Resource, view: ReadonlyMap<string, Resource>): InReach[] {
  return targets(thrower, view, Infinity);
}

/** What can be hurt within `reach` of `attacker` with no wall between, nearest first. */
function targets(
  attacker: Resource,
  view: ReadonlyMap<string, Resource>,
  reach: number,
): InReach[] {
  const measured = [...view.values()]
    .filter((entity) => entity.id !== attacker.id && canBeStruck(entity))
    .map((entity) => ({ entity, distance: gapBetween(attacker, entity) }));
  return nearest(measured, reach).filter(({ entity }) => !wallBetween(attacker, entity, view));
}

export function isStairs(entity: Resource): boolean {
  return entity.prototype === 'stairs-down' || entity.prototype === 'stairs-up';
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
