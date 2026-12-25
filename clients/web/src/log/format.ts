import {
  compactJson,
  exactJson,
  exactQuantity,
  formatLevel,
  formatNumber,
  formatPoint,
  formatQuantity,
} from '../format/units.ts';
import { numberField } from '../resources/fields.ts';
import { heardWhat } from './noiseWords.ts';
import type { LogBy, LogDraw, LogEntry } from './types.ts';

function isRange(value: unknown): value is { min: number; max: number } {
  return typeof value === 'object' && value !== null && 'min' in value && 'max' in value;
}

function isLiteral(value: unknown): boolean {
  return typeof value === 'boolean' || value === null || value === undefined;
}

export function fmtValue(value: unknown): string {
  if (typeof value === 'number') return formatNumber(value);
  if (isLiteral(value)) return String(value);
  if (isRange(value)) return `[${formatNumber(value.min)}, ${formatNumber(value.max)})`;
  if (Array.isArray(value)) return `[${value.map((element) => fmtValue(element)).join(', ')}]`;
  return compactJson(value);
}

export function drawText(draw: LogDraw): string {
  const parts = [(draw.for ?? 'draw') + ': ' + draw.dist];
  for (const [key, value] of Object.entries(draw)) {
    if (key === 'for' || key === 'dist' || key === 'value') continue;
    parts.push(`${key}=${fmtValue(value)}`);
  }
  parts.push(`-> value=${draw.dist === 'categorical' ? String(draw.value) : fmtValue(draw.value)}`);
  return parts.join(' ');
}

export function shortId(id: string): string {
  const [prefix, ...rest] = id.split(':');
  const suffix = rest.join(':');
  return `${prefix}:…${suffix.slice(-4)}`;
}

function effectParam(entry: LogEntry, key: 'target' | 'source' | 'listener'): string | null {
  const value = entry.loggedEffect?.params?.[key];
  return value && typeof value === 'string' ? value : null;
}

export function entityOf(entry: LogEntry): string | null {
  if (entry.resource) return entry.resource;
  const target = effectParam(entry, 'target') ?? effectParam(entry, 'listener');
  if (target !== null) return target;
  const firstEntityChange = (entry.changes ?? []).find((change) => change.type === 'entity');
  if (firstEntityChange) return firstEntityChange.id;
  return effectParam(entry, 'source');
}

/** The controller that sent an intent: a service's principal, or a user's short id. */
export function controllerName(by: LogBy | undefined): string {
  if (by === undefined) return 'controller';
  if (by.kind === 'service' && by.principal) return by.principal;
  if (by.kind === 'user' && by.sub) return 'user …' + by.sub.slice(-4);
  return by.kind;
}

function describeIntent(entry: LogEntry): string {
  return controllerName(entry.controller) + ' chose ' + (entry.actionSpec?.type ?? 'an action');
}

/** Where a missed line-attack landed, as text, or null when the result has no point. */
function landedAt(result: unknown): string | null {
  const point = result && typeof result === 'object' && 'point' in result ? result.point : null;
  if (point && typeof point === 'object' && 'x' in point && 'y' in point) {
    return formatPoint(point.x as number, point.y as number);
  }
  return null;
}

function hitText(result: unknown): string | null {
  return result && typeof result === 'object' && 'hit' in result && result.hit
    ? `hit ${result.hit}`
    : null;
}

function describeLineAttack(entry: LogEntry): string {
  const target = entry.loggedEffect?.params?.target;
  const result = entry.result;
  const at = `line-attack at ${target || 'unknown'}`;
  const hit = hitText(result);
  if (hit !== null) return `${at} -> ${hit}`;
  const landed = landedAt(result);
  return landed === null ? `${at} -> missed` : `${at} -> missed, landed at ${landed}`;
}

type Fields = Record<string, unknown>;

function fieldsOf(value: unknown): Fields {
  return value && typeof value === 'object' ? (value as Fields) : {};
}

// A creature died (`die`): the corpse it left, or why it was skipped. The entry's subject is the creature.
function describeDie(result: Fields): string {
  if (typeof result.corpse === 'string') return `dies, leaving ${shortId(result.corpse)}`;
  return 'dies' + (result.skipped ? ` -> skipped: ${String(result.skipped)}` : '');
}

// A wound bled (`bleed`): where the blood landed, or that it did not.
function describeBleed(result: Fields): string {
  if (typeof result.blood === 'string') {
    const at = pointText(result.at);
    const where =
      typeof result.on === 'string' ? `on the wall ${shortId(result.on)}` : 'on the floor';
    return `bleeds: ${shortId(result.blood)} ${where}` + (at === null ? '' : ` at ${at}`);
  }
  if (result.skipped) return `bleed -> skipped: ${String(result.skipped)}`;
  return 'does not bleed';
}

// Something aged into its next stage (`next-stage`): blood dried, a corpse rotted.
function describeNextStage(result: Fields): string {
  if (typeof result.into === 'string') return `${String(result.from)} becomes ${result.into}`;
  return 'next-stage' + (result.skipped ? ` -> skipped: ${String(result.skipped)}` : '');
}

const EFFECT_TEXT: Record<string, (result: Fields) => string> = {
  die: describeDie,
  bleed: describeBleed,
  'next-stage': describeNextStage,
};

// Someone heard a noise (`hear`), which has no result: what it learnt is in the params.
function describeHear(entry: LogEntry): string {
  const params = entry.loggedEffect?.params;
  const loudness = numberField(params, 'loudness');
  return (
    `hears ${heardWhat(params)}` +
    (loudness === undefined ? '' : `, loudness ${formatNumber(loudness)}`)
  );
}

function describeEffect(entry: LogEntry): string {
  const type = entry.loggedEffect?.type;
  if (type === 'line-attack') return describeLineAttack(entry);
  if (type === 'hear') return describeHear(entry);
  const text = type === undefined ? undefined : EFFECT_TEXT[type];
  if (text) return text(fieldsOf(entry.result));
  return describeAnyEffect(type, entry.result);
}

/** Whether `key` of an effect's result, found in `parent`, is a character level. A bare `level` may be a skill's. */
function isCharacterLevel(key: string, parent: string): boolean {
  return (
    key === 'levelBefore' || key === 'levelAfter' || (parent === 'attributes' && key === 'level')
  );
}

/** An effect's result with each character level in it as it is shown (`experience`, `level-up`). */
function withLevels(value: unknown, parent = ''): unknown {
  if (Array.isArray(value)) return value.map((element) => withLevels(element, parent));
  if (typeof value !== 'object' || value === null) return value;
  return Object.fromEntries(
    Object.entries(value).map(([key, each]: [string, unknown]) => [
      key,
      typeof each === 'number' && isCharacterLevel(key, parent)
        ? formatLevel(each)
        : withLevels(each, key),
    ]),
  );
}

function describeAnyEffect(type: string | undefined, result: unknown): string {
  return type + (result !== undefined ? ' -> ' + compactJson(withLevels(result)) : '');
}

// A channel moved on (a step part of the way): where it got to, and whether it was stopped there.
function describeProgress(entry: LogEntry): string {
  const result = entry.result as
    { at?: { x: number; y: number }; blocked?: boolean } | null | undefined;
  const type = entry.actionInProgress?.type ?? '';
  if (!result?.at) return 'progress ' + type;
  const where = formatPoint(result.at.x, result.at.y);
  return `${type} at ${where}` + (result.blocked ? ', blocked' : '');
}

function describeInterrupted(entry: LogEntry): string {
  const type = entry.actionInProgress?.type ?? '';
  const stopped = pointText(
    (entry.result as { stoppedAt?: unknown } | null | undefined)?.stoppedAt,
  );
  return 'interrupted ' + type + (stopped === null ? '' : ' at ' + stopped);
}

function pointText(value: unknown): string | null {
  const point = value as { x?: unknown; y?: unknown } | null | undefined;
  return typeof point?.x === 'number' && typeof point.y === 'number'
    ? formatPoint(point.x, point.y)
    : null;
}

/** What a `contact` entry touches besides `mover`: an entity id, or null for the area's boundary. */
export function contactPartner(contact: LogEntry, mover: string | null): string | null {
  const resources = (contact.result as { resources?: unknown } | null | undefined)?.resources;
  if (!Array.isArray(resources)) return null;
  const other = resources.find((id) => id !== mover);
  return typeof other === 'string' && other !== 'boundary' ? other : null;
}

const DESCRIBERS: Record<string, (entry: LogEntry) => string> = {
  'action-start': (entry) => 'start ' + (entry.actionInProgress?.type ?? ''),
  'action-progress': describeProgress,
  'action-end': (entry) => 'end ' + (entry.actionInProgress?.type ?? ''),
  queue: () => 'queue written',
  'action-cancelled': (entry) => 'cancelled ' + (entry.actionInProgress?.type ?? ''),
  effect: describeEffect,
  'action-interrupted': describeInterrupted,
  contact: (entry) =>
    'contact' + (entry.result === undefined ? '' : ' ' + compactJson(entry.result)),
  intent: describeIntent,
  snapshot: (entry) => 'snapshot (' + entry.changes.length + ' resources)',
};

export function describe(entry: LogEntry): string {
  return Object.hasOwn(DESCRIBERS, entry.kind) ? DESCRIBERS[entry.kind]!(entry) : entry.kind;
}

export function formatLogTime(time: number): string {
  return formatQuantity(time, 'time');
}

/** A game time with all its digits, for a tooltip. */
export function exactLogTime(time: number): string {
  return exactQuantity(time, 'time');
}

/** A draw with all its digits, for a tooltip: the log is information dense, only the display is short. */
export function exactDraw(draw: LogDraw): string {
  return exactJson(draw);
}

/** What a line's numbers were before they were cut (its result, else what was reported or heard), or undefined. */
export function exactDetail(entry: LogEntry): string | undefined {
  if (entry.loggedEffect?.type === 'hear') return exactJson(entry.loggedEffect.params);
  const exact = entry.result !== undefined ? entry.result : entry.reported;
  return exact === undefined || exact === null ? undefined : exactJson(exact);
}
