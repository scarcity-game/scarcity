import {
  exactJson,
  exactNumber,
  exactPoint,
  exactQuantity,
  formatLevel,
  formatNumber,
  formatPoint,
  formatQuantity,
  type Quantity,
} from '../format/units.ts';
import { actionObject, doing } from '../format/actionWords.ts';
import { draughtWords, effectName, effectState, enchantmentWords } from '../format/effectWords.ts';
import { field } from '../resources/fields.ts';
import { boundsOfEntity, cellOf, polygonOf, sizeOf } from '../components/shapes.ts';
import { cellFacts, cellKeyFacts, type CellLookup } from './cellFacts.ts';
import { isRemembered, type Resource } from '../resources/cache.ts';
import { numberAt, workingOn } from '../resources/timedEffects.ts';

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

/** The diameter (2 × radius, `docs/areas.md`, "Shapes"). */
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
  const x = numberOf(field(position, 'x'));
  const y = numberOf(field(position, 'y'));
  return x === null || y === null ? NOTHING : { value: formatPoint(x, y), title: exactPoint(x, y) };
}

/** What the action in progress is done to, in words: " goblin", or nothing. */
function objectText(params: unknown, lookup?: CellLookup): string {
  const object = actionObject(params);
  if (object === null) return '';
  if ('skill' in object) return ` ${object.skill}`;
  const target = lookup?.get(object.id);
  return target ? ` ${nameOf(target)}` : ' something';
}

/** Where the panel looks things up: the area's resources, and the game time now. */
export interface Surroundings {
  resources?: CellLookup;
  /** The area's game time, for how long an action still takes. */
  now?: number;
  /** For stairs: the name of the level they lead to. */
  leadsTo?: string;
}

/** From this `end` on an action never ends by itself (docs/actions.md, "Dormant mobs"). */
const FOREVER = 1e12;

/**
 * The action in progress and how long it still takes ("moving, 1 s left"; its params and times in the tooltip), or
 * "idle". Of a remembered one, what it was doing then: what it does now, or for how long, is unknown.
 */
export function actionOf(entity: Resource, around: Surroundings = {}): Shown {
  if (!isRemembered(entity)) return actionNow(entity, around);
  const { value, title } = actionNow(entity, { resources: around.resources });
  return { value: `${value} when last seen`, title };
}

function actionNow(entity: Resource, { resources, now }: Surroundings): Shown {
  const action = entity.actionInProgress as Record<string, unknown> | undefined;
  if (!action || typeof action !== 'object') return { value: 'idle' };
  const end = numberOf(action.end);
  const left = end === null || end >= FOREVER || now === undefined ? 0 : end - now;
  const time = left > 0 ? `, ${formatQuantity(left, 'time')} left` : '';
  return {
    value: `${doing(textOf(action.type))}${objectText(action.params, resources)}${time}`,
    title: exactJson(action),
  };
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

/** What is rarely looked for: folded away in the panel, and not on the hover card. */
function moreFacts(entity: Resource, cells?: CellLookup): Fact[] {
  return [
    { label: 'kind', value: textOf(entity.entityKind) },
    { label: 'mass', ...quantityOf(entity.mass, 'mass') },
    ...shapeFacts(entity, cells),
    ...wallCellFacts(entity, cells),
    { label: 'collision', value: collisionOf(entity.overlap) },
    { label: 'position', ...positionOf(entity.position) },
  ];
}

/** "8.25 / 10.5", or the hp alone when the entity doesn't say its most; no row when it isn't damageable. */
function hpFacts(entity: Resource): Fact[] {
  if (entity.damageable !== true) return [];
  const hp = plainNumber(entity.hp);
  if (numberOf(entity.maxHp) === null) return [{ label: 'hp', ...hp }];
  const most = plainNumber(entity.maxHp);
  return [
    { label: 'hp', value: `${hp.value} / ${most.value}`, title: `${hp.title} / ${most.title}` },
  ];
}

/** The rows of the given number keys; a key the entity lacks has no row. */
function numberFacts(entity: Resource, keys: readonly string[]): Fact[] {
  return keys
    .filter((key) => entity[key] !== undefined)
    .map((key) => ({ label: key, ...plainNumber(entity[key]) }));
}

/** The character level and the progress to the next; no row for what has no attributes. */
function levelFacts(entity: Resource): Fact[] {
  if (entity.level === undefined) return [];
  const level = numberOf(entity.level);
  const shown = level === null ? NOTHING : { value: formatLevel(level), title: exactNumber(level) };
  return [{ label: 'level', ...shown }];
}

function factionFacts(entity: Resource): Fact[] {
  return entity.faction === undefined ? [] : [{ label: 'faction', value: textOf(entity.faction) }];
}

/** What acts, or does something now: everything but the likes of walls, stairs and corpses. */
function actionFacts(entity: Resource, around: Surroundings): Fact[] {
  const still = entity.entityKind === 'fixed' && entity.actionInProgress === undefined;
  return still ? [] : [{ label: 'action', ...actionOf(entity, around) }];
}

/**
 * Where stairs lead: their direction (from the prototype, `stairs-down` or `stairs-up`), and the
 * area's name: what the stairs say, or for older ones that don't, `read`, once the client has read
 * that area.
 */
export function stairsFacts(entity: Resource, read?: string): Fact[] {
  const direction = /^stairs-(up|down)$/.exec(String(entity.prototype ?? ''))?.[1];
  if (!direction) return [];
  const leadsTo = typeof entity.leadsTo === 'string' ? entity.leadsTo : read;
  return [
    {
      label: 'leads',
      value: leadsTo ? `${direction} to ${leadsTo}` : `${direction} (to another level)`,
    },
  ];
}

/** The rows of a panel: those always shown, and those folded away. */
export interface Facts {
  main: Fact[];
  more: Fact[];
}

/** A row for each thing that works on it for a while; none for one last seen some time ago. */
function workingFacts(entity: Resource, { now }: Surroundings): Fact[] {
  if (now === undefined || isRemembered(entity)) return [];
  return workingOn(entity, now).map((effect) => ({
    label: effectName(effect.name, effect.level),
    ...effectState(effect, now),
  }));
}

/** What the prize does for the creature that holds it (docs/items.md, "The prize"). */
function mightFacts(entity: Resource): Fact[] {
  const might = numberOf(entity.might);
  return might === null
    ? []
    : [
        {
          label: 'holds',
          value: `the prize: ${formatNumber(might)} times its attributes and skills`,
        },
      ];
}

/** The rows for an entity, what a player looks for first on top. */
export function entityFacts(entity: Resource, around: Surroundings = {}): Facts {
  return {
    main: [
      ...stairsFacts(entity, around.leadsTo),
      ...mightFacts(entity),
      ...hpFacts(entity),
      ...levelFacts(entity),
      ...(entity.speed === undefined
        ? []
        : [{ label: 'speed', ...quantityOf(numberAt(entity, 'speed', around.now), 'speed') }]),
      ...workingFacts(entity, around),
      ...actionFacts(entity, around),
      ...factionFacts(entity),
      ...numberFacts(entity, ['strength', 'dexterity', 'intelligence']),
    ],
    more: moreFacts(entity, around.resources),
  };
}

/** The rows for an item: what drinking or wearing it does, its mass, and how many of it when it is counted. */
export function itemFacts(item: Resource): Fact[] {
  const draught = draughtWords(item);
  const enchantment = enchantmentWords(item);
  return [
    ...(draught ? [{ label: 'drunk', ...draught }] : []),
    ...(enchantment ? [{ label: 'worn', ...enchantment }] : []),
    { label: 'mass', ...quantityOf(item.mass, 'mass') },
    ...numberFacts(item, ['count']),
  ];
}

/** The rows of the panel for an area: what it is (it has no size; its walls are its edge). */
export function areaFacts(area: Resource): Fact[] {
  return [
    { label: 'name', value: textOf(area.name) },
    // `depth` is always written; absent reads as 0 (`docs/areas.md`).
    { label: 'depth', ...(area.depth === undefined ? { value: '0' } : plainNumber(area.depth)) },
    { label: 'game time', ...quantityOf(area.time, 'time') },
  ];
}

/** The panel's rows for any resource. */
export function factsOf(resource: Resource, around: Surroundings = {}): Facts {
  switch (resource.resourceKind) {
    case 'area':
      return { main: areaFacts(resource), more: [] };
    case 'cell':
      return { main: cellFacts(resource, around.resources), more: [] };
    case 'item':
      return { main: itemFacts(resource), more: [] };
    default:
      return entityFacts(resource, around);
  }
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
