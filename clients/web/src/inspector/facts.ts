import {
  compactJson,
  exactJson,
  exactNumber,
  exactPoint,
  exactQuantity,
  formatNumber,
  formatPoint,
  formatQuantity,
  type Quantity,
} from '../format/units.ts';
import { boundsOfEntity, cellOf, polygonOf, sizeOf } from '../components/shapes.ts';
import { cellFacts, cellKeyFacts, type CellLookup } from './cellFacts.ts';
import type { Resource } from '../resources/cache.ts';

/** One row of the entity panel: a label and the value as shown, with the exact value as its tooltip. */
export interface Fact {
  label: string;
  value: string;
  /** The numbers of `value` as the server sent them, when `value` shortens them. */
  title?: string;
}

/** A value as shown and as the server sent it. */
export interface Shown {
  value: string;
  title?: string;
}

/** What a missing value shows as. The client never estimates one. */
export const MISSING = '—';

const NOTHING: Shown = { value: MISSING };

function numberOf(value: unknown): number | null {
  return typeof value === 'number' && Number.isFinite(value) ? value : null;
}

function textOf(value: unknown): string {
  return typeof value === 'string' && value !== '' ? value : MISSING;
}

/** A number without a unit (hp), or "—"; 4 significant figures, the exact number as the tooltip. */
export function plainNumber(value: unknown): Shown {
  const parsed = numberOf(value);
  return parsed === null ? NOTHING : { value: formatNumber(parsed), title: exactNumber(parsed) };
}

/** A physical quantity in the unit that fits it, or "—" when the server didn't send one. */
export function quantityOf(value: unknown, quantity: Quantity): Shown {
  const parsed = numberOf(value);
  return parsed === null
    ? NOTHING
    : { value: formatQuantity(parsed, quantity), title: exactQuantity(parsed, quantity) };
}

/** The diameter (2 × radius, `docs/resources.md`). */
export function diameterOf(radius: unknown): Shown {
  const radiusValue = numberOf(radius);
  return radiusValue === null ? NOTHING : quantityOf(2 * radiusValue, 'length');
}

/** Whether others can overlap it. `overlap` is always written; absent reads as false. */
export function collisionOf(overlap: unknown): string {
  return overlap === true ? 'others can overlap it' : 'solid: others cannot overlap it';
}

/** A position, scaled like a length. */
export function positionOf(position: unknown): Shown {
  const point = position as { x?: unknown; y?: unknown } | undefined;
  const x = numberOf(point?.x);
  const y = numberOf(point?.y);
  return x === null || y === null ? NOTHING : { value: formatPoint(x, y), title: exactPoint(x, y) };
}

/** Who picks its actions: a controller (`{kind, principal | sub}`), a behaviour, or no one. */
export function controllerOf(entity: Resource): string {
  const controller = entity.controller as Record<string, unknown> | undefined;
  if (controller && typeof controller === 'object') {
    const who = controller.principal ?? controller.sub;
    return `${textOf(controller.kind)} ${textOf(who)}`;
  }
  const behaviour = entity.behaviour as Record<string, unknown> | undefined;
  if (behaviour && typeof behaviour === 'object') return `behaviour: ${textOf(behaviour.kind)}`;
  return MISSING;
}

/** The action in progress, its params and its game times (numbers cut, exact in the tooltip), or "idle". */
export function actionOf(entity: Resource): Shown {
  const action = entity.actionInProgress as Record<string, unknown> | undefined;
  if (!action || typeof action !== 'object') return { value: 'idle' };
  function textWith(json: (value: unknown) => string, time: (seconds: number) => string): string {
    const actionParam = action;
    if (!actionParam) return '';
    const params = actionParam.params === undefined ? '' : ` ${json(actionParam.params)}`;
    const start = numberOf(actionParam.start);
    const end = numberOf(actionParam.end);
    const span = start === null || end === null ? '' : `, game time ${time(start)} to ${time(end)}`;
    return `${textOf(actionParam.type)}${params}${span}`;
  }
  const value = textWith(compactJson, (seconds) => formatQuantity(seconds, 'time'));
  const exact = textWith(exactJson, (seconds) => exactQuantity(seconds, 'time'));
  return exact === value ? { value } : { value, title: exact };
}

function identityFacts(entity: Resource): Fact[] {
  return [
    { label: 'name', value: textOf(entity.name) },
    { label: 'prototype', value: textOf(entity.prototype) },
    { label: 'kind', value: textOf(entity.entityKind) },
  ];
}

/** What a polygon entity shows instead of a diameter: its material, vertex count and bounding size. */
export function polygonFacts(entity: Resource, cells?: CellLookup): Fact[] {
  const polygon = polygonOf(entity, cells);
  const bounds = boundsOfEntity(entity, cells);
  if (!polygon || !bounds) return [];
  const { width, height } = sizeOf(bounds);
  return [
    { label: 'material', value: textOf(entity.material) },
    { label: 'vertices', value: String(polygon.length) },
    sizeFact(width, height),
  ];
}

function sizeFact(width: number, height: number): Fact {
  const shownWidth = quantityOf(width, 'length');
  const shownHeight = quantityOf(height, 'length');
  return {
    label: 'size',
    value: `${shownWidth.value} × ${shownHeight.value} (bounding box)`,
    title: `${shownWidth.title} × ${shownHeight.title}`,
  };
}

function shapeFacts(entity: Resource, cells?: CellLookup): Fact[] {
  const polygon = polygonFacts(entity, cells);
  return polygon.length > 0 ? polygon : [{ label: 'diameter', ...diameterOf(entity.radius) }];
}

/** A wall's cell: its kind, neighbours, clearance and edge widths, under the wall's own facts. */
function wallCellFacts(entity: Resource, cells?: CellLookup): Fact[] {
  const cell = cellOf(entity, cells);
  return cell ? cellKeyFacts(cell, cells, 'cell') : [];
}

function physicalFacts(entity: Resource, cells?: CellLookup): Fact[] {
  const facts: Fact[] = [
    { label: 'mass', ...quantityOf(entity.mass, 'mass') },
    ...shapeFacts(entity, cells),
    ...wallCellFacts(entity, cells),
    { label: 'collision', value: collisionOf(entity.overlap) },
  ];
  if (entity.damageable === true) facts.push({ label: 'hp', ...plainNumber(entity.hp) });
  facts.push({ label: 'speed', ...quantityOf(entity.speed, 'speed') });
  facts.push({ label: 'position', ...positionOf(entity.position) });
  return facts;
}

const ATTRIBUTES = ['level', 'strength', 'dexterity', 'intelligence'] as const;

/** A creature's attributes (plain numbers, like hp) and faction; a key the entity lacks has no row. */
export function creatureFacts(entity: Resource): Fact[] {
  const attributes = ATTRIBUTES.filter((key) => entity[key] !== undefined).map((key) => ({
    label: key,
    ...plainNumber(entity[key]),
  }));
  const faction =
    entity.faction === undefined ? [] : [{ label: 'faction', value: textOf(entity.faction) }];
  return [...attributes, ...faction];
}

/**
 * Where stairs lead: their direction (from the prototype, `stairs-down` or
 * `stairs-up`) and the paired stairs' id, "not made yet" while the level
 * beyond doesn't exist. `leadsTo` is the name of the level they lead to, once the client has
 * read that area (the stairs carry only its id, `toArea`).
 */
export function stairsFacts(entity: Resource, leadsTo?: string): Fact[] {
  const direction = /^stairs-(up|down)$/.exec(String(entity.prototype ?? ''))?.[1];
  if (!direction) return [];
  return [
    {
      label: 'leads',
      value: leadsTo ? `${direction} to ${leadsTo}` : `${direction} (to another level)`,
    },
    { label: 'paired stairs', value: textOf(entity.to).replace(MISSING, 'not made yet') },
  ];
}

/** The rows of the entity panel, in order (#79). */
export function entityFacts(entity: Resource, cells?: CellLookup, leadsTo?: string): Fact[] {
  return [
    ...identityFacts(entity),
    ...stairsFacts(entity, leadsTo),
    ...physicalFacts(entity, cells),
    ...creatureFacts(entity),
    { label: 'action', ...actionOf(entity) },
    { label: 'controller', value: controllerOf(entity) },
  ];
}

/** The rows of the panel for an area: what it is (it has no size; its walls are its edge). */
export function areaFacts(area: Resource): Fact[] {
  return [
    { label: 'name', value: textOf(area.name) },
    // `depth` is always written; absent reads as 0 (`docs/resources.md`).
    { label: 'depth', ...(area.depth === undefined ? { value: '0' } : plainNumber(area.depth)) },
    { label: 'game time', ...quantityOf(area.time, 'time') },
  ];
}

/** The panel's rows for any resource. */
export function factsOf(resource: Resource, cells?: CellLookup, leadsTo?: string): Fact[] {
  if (resource.resourceKind === 'area') return areaFacts(resource);
  if (resource.resourceKind === 'cell') return cellFacts(resource, cells);
  return entityFacts(resource, cells, leadsTo);
}

/** What a resource is called in lists and headings: its name, else its kind, else its id. */
export function nameOf(resource: Resource): string {
  if (typeof resource.name === 'string' && resource.name !== '') return resource.name;
  if (typeof resource.prototype === 'string') return resource.prototype;
  if (resource.resourceKind === 'cell' && typeof resource.kind === 'string') {
    return `${resource.kind} cell`;
  }
  return resource.id;
}
