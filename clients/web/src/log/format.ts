import {
  compactJson,
  exactJson,
  exactQuantity,
  formatLevel,
  formatNumber,
  formatPoint,
  formatQuantity,
} from '../format/units.ts';
import { field, numberField, type Controller, type Point } from '../resources/fields.ts';
import { heardWhat } from './noiseWords.ts';
import {
  bleedResult,
  contactResources,
  dieResult,
  lineAttackResult,
  nextStageResult,
  progressResult,
  stopResult,
} from './results.ts';
import type { LogDraw, LogEntry, LogKind } from './types.ts';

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
export function controllerName(by: Controller | undefined): string {
  if (by === undefined) return 'controller';
  if (by.kind === 'service' && by.principal) return by.principal;
  if (by.kind === 'user' && by.sub) return 'user …' + by.sub.slice(-4);
  return by.kind;
}

function describeIntent(entry: LogEntry): string {
  return controllerName(entry.controller) + ' chose ' + (entry.actionSpec?.type ?? 'an action');
}

/** " at (3, 2.5) m", or nothing for no point. */
function atText(point: Point | null): string {
  return point === null ? '' : ` at ${formatPoint(point.x, point.y)}`;
}

function describeLineAttack(entry: LogEntry): string {
  const target = entry.loggedEffect?.params?.target;
  const { hit, point } = lineAttackResult(entry);
  const at = `line-attack at ${target || 'unknown'}`;
  if (hit) return `${at} -> hit ${hit}`;
  return `${at} -> missed` + (point === null ? '' : `, landed${atText(point)}`);
}

// A creature died (`die`): the corpse it left, or why it was skipped. The entry's subject is the creature.
function describeDie(entry: LogEntry): string {
  const { corpse, skipped } = dieResult(entry);
  if (corpse !== undefined) return `dies, leaving ${shortId(corpse)}`;
  return 'dies' + (skipped ? ` -> skipped: ${skipped}` : '');
}

// A wound bled (`bleed`): where the blood landed, or that it did not.
function describeBleed(entry: LogEntry): string {
  const { blood, on, at, skipped } = bleedResult(entry);
  if (blood !== undefined) {
    const where = on === undefined ? 'on the floor' : `on the wall ${shortId(on)}`;
    return `bleeds: ${shortId(blood)} ${where}${atText(at)}`;
  }
  return skipped ? `bleed -> skipped: ${skipped}` : 'does not bleed';
}

// Something aged into its next stage (`next-stage`): blood dried, a corpse rotted.
function describeNextStage(entry: LogEntry): string {
  const { from, into, skipped } = nextStageResult(entry);
  if (into !== undefined) return `${from} becomes ${into}`;
  return 'next-stage' + (skipped ? ` -> skipped: ${skipped}` : '');
}

// Someone heard a noise (`hear`), which has no result: what it learnt is in the params.
function describeHear(entry: LogEntry): string {
  const params = entry.loggedEffect?.params;
  const loudness = numberField(params, 'loudness');
  return (
    `hears ${heardWhat(params)}` +
    (loudness === undefined ? '' : `, loudness ${formatNumber(loudness)}`)
  );
}

// An attack was felt by one who did not see its maker (`feel`): all it learnt is in the params.
function describeFeel(entry: LogEntry): string {
  const params = entry.loggedEffect?.params;
  const direction = field<unknown>(params, 'direction');
  const from = typeof direction === 'string' ? `the ${direction}` : 'right here';
  return `feels ${field(params, 'hit') === true ? 'a hit' : 'a miss'} from ${from}`;
}

const EFFECT_DESCRIBERS: Readonly<Record<string, (entry: LogEntry) => string>> = {
  'line-attack': describeLineAttack,
  hear: describeHear,
  feel: describeFeel,
  die: describeDie,
  bleed: describeBleed,
  'next-stage': describeNextStage,
};

function describeEffect(entry: LogEntry): string {
  const type = entry.loggedEffect?.type;
  const describeType = type === undefined ? undefined : EFFECT_DESCRIBERS[type];
  return describeType ? describeType(entry) : describeAnyEffect(type, entry.result);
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
  const { at, blocked } = progressResult(entry);
  const type = entry.actionInProgress?.type ?? '';
  if (at === null) return 'progress ' + type;
  return `${type}${atText(at)}` + (blocked ? ', blocked' : '');
}

function describeInterrupted(entry: LogEntry): string {
  const type = entry.actionInProgress?.type ?? '';
  return `interrupted ${type}${atText(stopResult(entry).stoppedAt)}`;
}

/** What a `contact` entry touches besides `mover`: an entity id, or null for the area's boundary. */
export function contactPartner(contact: LogEntry, mover: string | null): string | null {
  const other = contactResources(contact).find((id) => id !== mover);
  return typeof other === 'string' && other !== 'boundary' ? other : null;
}

const DESCRIBERS: Readonly<Record<LogKind, (entry: LogEntry) => string>> = {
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
  'catch-up': () => 'catch-up',
};

function isLogKind(kind: string): kind is LogKind {
  return Object.hasOwn(DESCRIBERS, kind);
}

/** What the entry says; one of a kind this client doesn't know is named by its kind. */
export function describe(entry: LogEntry): string {
  return isLogKind(entry.kind) ? DESCRIBERS[entry.kind](entry) : entry.kind;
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
