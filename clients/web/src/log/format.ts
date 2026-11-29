import { compactJson, exactJson, exactQuantity, formatNumber, formatPoint, formatQuantity } from '../format/units.ts'
import type { LogBy, LogDraw, LogEntry } from './types.ts'

function isRange(v: unknown): v is { min: number; max: number } {
  return typeof v === 'object' && v !== null && 'min' in v && 'max' in v
}

function isLiteral(v: unknown): boolean {
  return typeof v === 'boolean' || v === null || v === undefined
}

export function fmtValue(v: unknown): string {
  if (typeof v === 'number') return formatNumber(v)
  if (isLiteral(v)) return String(v)
  if (isRange(v)) return `[${formatNumber(v.min)}, ${formatNumber(v.max)})`
  if (Array.isArray(v)) return `[${v.map(fmtValue).join(', ')}]`
  return compactJson(v)
}

export function drawText(d: LogDraw): string {
  const parts = [(d.for ?? 'draw') + ': ' + d.dist]
  for (const [key, value] of Object.entries(d)) {
    if (key === 'for' || key === 'dist' || key === 'value') continue
    parts.push(`${key}=${fmtValue(value)}`)
  }
  parts.push(`-> value=${d.dist === 'categorical' ? String(d.value) : fmtValue(d.value)}`)
  return parts.join(' ')
}

export function shortId(id: string): string {
  const [prefix, ...rest] = id.split(':')
  const suffix = rest.join(':')
  return `${prefix}:…${suffix.slice(-4)}`
}

function effectParam(e: LogEntry, key: 'target' | 'source'): string | null {
  const value = e.loggedEffect?.params?.[key]
  return value && typeof value === 'string' ? value : null
}

export function entityOf(e: LogEntry): string|null {
  if (e.resource) return e.resource
  const target = effectParam(e, 'target')
  if (target !== null) return target
  const firstEntityChange = (e.changes ?? []).find(c => c.type === 'entity')
  if (firstEntityChange) return firstEntityChange.id
  return effectParam(e, 'source')
}

/** The controller that sent an intent: a service's principal, or a user's short id. */
export function controllerName(by: LogBy | undefined): string {
  if (by === undefined) return 'controller'
  if (by.kind === 'service' && by.principal) return by.principal
  if (by.kind === 'user' && by.sub) return 'user …' + by.sub.slice(-4)
  return by.kind
}

/** The draw a controller reported with its intent (`reported.draw`), as the log carries it, or null. */
export function reportedDraw(e: LogEntry): LogDraw | null {
  const reported = e.reported
  if (typeof reported !== 'object' || reported === null) return null
  const draw = (reported as { draw?: unknown }).draw
  if (typeof draw !== 'object' || draw === null || Array.isArray(draw)) return null
  if (typeof (draw as { dist?: unknown }).dist !== 'string') return null
  return draw as LogDraw
}

/** The probability of a reported categorical draw's value (weights[value] / sum), or null. */
function reportedP(draw: LogDraw): number | null {
  const weights = draw.weights
  if (draw.dist !== 'categorical' || !Array.isArray(weights) || typeof draw.value !== 'number') return null
  const w = weights[draw.value]
  const sum = weights.reduce((a: number, b: unknown) => a + (typeof b === 'number' ? b : 0), 0)
  return typeof w === 'number' && sum > 0 ? w / sum : null
}

function describeIntent(e: LogEntry): string {
  const text = controllerName(e.controller) + ' chose ' + (e.actionSpec?.type ?? 'an action')
  const draw = reportedDraw(e)
  if (draw === null) return text
  const parts: string[] = []
  const p = reportedP(draw)
  if (p !== null) parts.push('p = ' + formatNumber(p))
  if (typeof draw.u === 'number') parts.push('u = ' + formatNumber(draw.u))
  return parts.length > 0 ? `${text} (reported: ${parts.join(', ')})` : `${text} (reported)`
}

/** Where a missed line-attack landed, as text, or null when the result has no point. */
function landedAt(result: unknown): string | null {
  const point = (result && typeof result === 'object' && 'point' in result) ? result.point : null
  if (point && typeof point === 'object' && 'x' in point && 'y' in point) {
    return formatPoint(point.x as number, point.y as number)
  }
  return null
}

function hitText(result: unknown): string | null {
  return result && typeof result === 'object' && 'hit' in result ? `hit ${result.hit || 'unknown'}` : null
}

function describeLineAttack(e: LogEntry): string {
  const target = e.loggedEffect?.params?.target
  const result = e.result
  const at = `line-attack at ${target || 'unknown'}`
  const hit = hitText(result)
  if (hit !== null) return `${at} -> ${hit}`
  const landed = landedAt(result)
  return landed === null ? `${at} -> missed` : `${at} -> missed, landed at ${landed}`
}

type Fields = Record<string, unknown>

function fieldsOf(value: unknown): Fields {
  return value && typeof value === 'object' ? (value as Fields) : {}
}

// A creature died (`die`): the corpse it left, or why it was skipped. The entry's subject is the creature.
function describeDie(result: Fields): string {
  if (typeof result.corpse === 'string') return `dies, leaving ${shortId(result.corpse)}`
  return 'dies' + (result.skipped ? ` -> skipped: ${String(result.skipped)}` : '')
}

// A wound bled (`bleed`): where the blood landed, or that it did not.
function describeBleed(result: Fields): string {
  if (typeof result.blood === 'string') {
    const at = pointText(result.at)
    const where = typeof result.on === 'string' ? `on the wall ${shortId(result.on)}` : 'on the floor'
    return `bleeds: ${shortId(result.blood)} ${where}` + (at === null ? '' : ` at ${at}`)
  }
  if (result.skipped) return `bleed -> skipped: ${String(result.skipped)}`
  return 'does not bleed'
}

// Something aged into its next stage (`next-stage`): blood dried, a corpse rotted.
function describeNextStage(result: Fields): string {
  if (typeof result.into === 'string') return `${String(result.from)} becomes ${result.into}`
  return 'next-stage' + (result.skipped ? ` -> skipped: ${String(result.skipped)}` : '')
}

const EFFECT_TEXT: Record<string, (result: Fields) => string> = {
  die: describeDie,
  bleed: describeBleed,
  'next-stage': describeNextStage,
}

function describeEffect(e: LogEntry): string {
  const type = e.loggedEffect?.type
  if (type === 'line-attack') return describeLineAttack(e)
  const text = type === undefined ? undefined : EFFECT_TEXT[type]
  if (text) return text(fieldsOf(e.result))
  return describeAnyEffect(type, e.result)
}

function describeAnyEffect(type: string | undefined, result: unknown): string {
  return type + (result !== undefined ? ' -> ' + compactJson(result) : '')
}

// A channel moved on (a step part of the way): where it got to, and whether it was stopped there.
function describeProgress(e: LogEntry): string {
  const result = e.result as { at?: { x: number; y: number }; blocked?: boolean } | null | undefined
  const type = e.actionInProgress?.type ?? ''
  if (!result?.at) return 'progress ' + type
  const where = formatPoint(result.at.x, result.at.y)
  return `${type} at ${where}` + (result.blocked ? ', blocked' : '')
}

function describeInterrupted(e: LogEntry): string {
  const type = e.actionInProgress?.type ?? ''
  const stopped = pointText((e.result as { stoppedAt?: unknown } | null | undefined)?.stoppedAt)
  return 'interrupted ' + type + (stopped === null ? '' : ' at ' + stopped)
}

function pointText(value: unknown): string | null {
  const p = value as { x?: unknown; y?: unknown } | null | undefined
  return typeof p?.x === 'number' && typeof p.y === 'number' ? formatPoint(p.x, p.y) : null
}

/** What a `contact` entry touches besides `mover`: an entity id, or null for the area's boundary. */
export function contactPartner(contact: LogEntry, mover: string | null): string | null {
  const resources = (contact.result as { resources?: unknown } | null | undefined)?.resources
  if (!Array.isArray(resources)) return null
  const other = resources.find((id) => id !== mover)
  return typeof other === 'string' && other !== 'boundary' ? other : null
}

const DESCRIBERS: Record<string, (e: LogEntry) => string> = {
  'action-start': (e) => 'start ' + (e.actionInProgress?.type ?? ''),
  'action-progress': describeProgress,
  'action-end': (e) => 'end ' + (e.actionInProgress?.type ?? ''),
  queue: () => 'queue written',
  'action-cancelled': (e) => 'cancelled ' + (e.actionInProgress?.type ?? ''),
  effect: describeEffect,
  'action-interrupted': describeInterrupted,
  contact: (e) => 'contact' + (e.result === undefined ? '' : ' ' + compactJson(e.result)),
  intent: describeIntent,
  snapshot: (e) => 'snapshot (' + e.changes.length + ' resources)',
}

export function describe(e: LogEntry): string {
  return Object.hasOwn(DESCRIBERS, e.kind) ? DESCRIBERS[e.kind]!(e) : e.kind
}

export function formatLogTime(t: number): string {
  return formatQuantity(t, 'time')
}

/** A game time with all its digits, for a tooltip. */
export function exactLogTime(t: number): string {
  return exactQuantity(t, 'time')
}

/** A draw with all its digits, for a tooltip: the log is information dense, only the display is short. */
export function exactDraw(d: LogDraw): string {
  return exactJson(d)
}

/** What a line's numbers were before they were cut (its result, else what was reported), or undefined. */
export function exactDetail(e: LogEntry): string | undefined {
  const exact = e.result !== undefined ? e.result : e.reported
  return exact === undefined || exact === null ? undefined : exactJson(exact)
}