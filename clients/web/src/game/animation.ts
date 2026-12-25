import type { LogChange, LogEntry } from '../log/types.ts';
import type { Resource } from '../resources/cache.ts';
import { applyEntry } from '../replay/replay.ts';

/**
 * Presentation only. An advance plays for a fixed wall time, the viewer's preference (`PREFS.animationDuration`,
 * #539), whatever game time it spans: an entry at game time `t` of an advance that runs from `t0` to `t1`
 * plays at `(t - t0) / (t1 - t0)` of that time. The server's state is the truth; the animation only
 * shows what already happened.
 */

/** The wall time an advance plays for when the viewer never chose one (ms). */
export const DEFAULT_ANIMATION_MS = 500;

/** The duration that means "no animation": every advance snaps to its end state. */
export const SKIP_ANIMATION = 0;

export interface Point {
  x: number;
  y: number;
}

/** One advance: the entries that share an `advance` (`docs/log.md`). */
export interface Advance {
  entries: readonly LogEntry[];
  /** Whether any entry shows something happening; an advance without one has nothing to play. */
  playable: boolean;
}

/** The entries that show something happening. Intents and snapshots change nothing on the screen. */
const PLAYABLE = new Set([
  'action-start',
  'action-progress',
  'action-end',
  'action-interrupted',
  'action-cancelled',
  'effect',
]);

/**
 * Splits log entries (in seq order) into advances: the entries that share an
 * `advance` are one (`docs/log.md`). An advance holds an `intent` for every mob
 * turn decided inside it, so intents don't mark where one ends; only entries
 * stored before `advance` existed are split at each intent. Snapshots are
 * dropped; entries before the first boundary form an advance of their own.
 */
export function splitAdvances(entries: readonly LogEntry[]): Advance[] {
  const groups: LogEntry[][] = [];
  let previous: LogEntry | undefined;
  for (const entry of entries) {
    if (entry.kind === 'snapshot') continue;
    if (previous === undefined || startsAdvance(entry, previous)) groups.push([entry]);
    else groups[groups.length - 1]!.push(entry);
    previous = entry;
  }
  return groups.map((group) => ({
    entries: group,
    playable: group.some((entry) => PLAYABLE.has(entry.kind)),
  }));
}

function startsAdvance(entry: LogEntry, previous: LogEntry): boolean {
  if (entry.advance !== undefined && previous.advance !== undefined)
    return entry.advance !== previous.advance;
  return entry.kind === 'intent';
}

/** How far through an advance started at `startedAt`, 0 to 1. Wall time is passed in, never read. */
export function advanceProgress(startedAt: number, now: number, duration: number): number {
  if (!(duration > 0)) return 1;
  return Math.min(1, Math.max(0, (now - startedAt) / duration));
}

export function lerpPoint(from: Point, to: Point, progress: number): Point {
  return { x: from.x + (to.x - from.x) * progress, y: from.y + (to.y - from.y) * progress };
}

export function pointOf(value: unknown): Point | null {
  const point = value as Partial<Point> | null | undefined;
  return point && typeof point.x === 'number' && typeof point.y === 'number'
    ? { x: point.x, y: point.y }
    : null;
}

/**
 * A segment one entity moves along: from `from` at `start` to `to` at `end`, both as a fraction (0 to 1)
 * of the advance's playing time.
 */
export interface Motion {
  id: string;
  from: Point;
  to: Point;
  start: number;
  end: number;
}

/**
 * Where a moving entity is headed in this entry: for the end of a `step` its
 * `params.to`, or `result.stoppedAt` when it was blocked (`result.reached` is
 * false); for the end of a `fly` its `params.to`. Anything else, and anything
 * malformed, falls back to the position in the entry's resulting state.
 */
export function motionTarget(entry: LogEntry, change: LogChange): Point | null {
  const resulting = pointOf(change.state?.position);
  if (entry.kind === 'action-interrupted' && entry.resource === change.id) {
    return resulting ?? interruptedAt(entry);
  }
  if (entry.kind !== 'action-end' || entry.resource !== change.id) return resulting;
  return actionTarget(entry) ?? resulting;
}

/** Where an interrupted step stopped: the mover stays there, it never goes on to `params.to`. */
function interruptedAt(entry: LogEntry): Point | null {
  return pointOf((entry.result as { stoppedAt?: unknown } | null | undefined)?.stoppedAt);
}

function actionTarget(entry: LogEntry): Point | null {
  const action = entry.actionInProgress;
  switch (action?.type) {
    case 'step':
      return stepTarget(entry, action.params?.to);
    case 'fly':
      return pointOf(action.params?.to);
    default:
      return null;
  }
}

function stepTarget(entry: LogEntry, to: unknown): Point | null {
  const result = entry.result as { reached?: unknown; stoppedAt?: unknown } | null | undefined;
  const stopped = result?.reached === false ? pointOf(result.stoppedAt) : null;
  return stopped ?? pointOf(to);
}

/** A log entry placed on the advance's playing time: `at` is a fraction (0 to 1) of it. */
interface Timed {
  entry: LogEntry;
  at: number;
}

/** An entity an effect acted upon, from `from` (a fraction of the playing time) to the end. */
interface ActedUpon {
  id: string;
  type: string;
  from: number;
}

/**
 * What an advance does, from the state just before it: the state after it, its entries placed
 * on its playing time, the segment each moved entity travels and the entities acted upon.
 */
export interface AdvancePlan {
  before: ReadonlyMap<string, Resource>;
  after: ReadonlyMap<string, Resource>;
  /** The playable entries by the moment they show, in log order for the same moment. */
  timed: readonly Timed[];
  motions: readonly Motion[];
  actedUpon: readonly ActedUpon[];
}

/** The last fraction of the playing time an effect's targets are marked for, at least. */
const ACTED_UPON_TAIL = 0.25;

/**
 * Maps game time to the advance's playing time: `(t - t0) / (t1 - t0)`, `t0` and `t1` being the
 * first and last game time of its entries. With no game time passing (`t1 == t0`) a motion spans
 * the whole of it and an instant shows at its end: the changes play together.
 */
export class Timeline {
  readonly start: number;
  private readonly span: number;

  constructor(entries: readonly LogEntry[]) {
    const times = entries.map((entry) => entry.time);
    this.start = Math.min(...times);
    this.span = Math.max(...times) - this.start;
  }

  /** Where an instant at game time `time` shows (0 to 1). */
  at(time: number): number {
    return this.span > 0 ? clamp01((time - this.start) / this.span) : 1;
  }

  /** Where a motion that began at game time `time` starts (0 to 1). */
  startAt(time: number): number {
    return this.span > 0 ? clamp01((time - this.start) / this.span) : 0;
  }

  /** Where an effect's targets are marked from: its moment, but for the last quarter at least. */
  markedFrom(time: number): number {
    return this.span > 0 ? Math.min(this.at(time), 1 - ACTED_UPON_TAIL) : 0;
  }
}

function clamp01(value: number): number {
  return Math.min(1, Math.max(0, value));
}

/** The entries that carry an entity's own action to a position: the end, an interruption, a channel's progress. */
const MOVES_OWN = new Set(['action-end', 'action-interrupted', 'action-progress']);

/**
 * Finds the segments the entries of an advance move entities along, each from the game time its
 * action (or its last leg, for a channel's progress) began to the entry's, on the timeline.
 */
class MotionRecorder {
  readonly motions: Motion[] = [];
  /** The game time each entity's action (or its last leg) began, by entity. */
  private readonly began = new Map<string, number>();

  constructor(
    private readonly timeline: Timeline,
    private readonly running: ReadonlyMap<string, Resource>,
  ) {}

  /** Call before the entry is applied to `running`. */
  record(entry: LogEntry): void {
    if (entry.kind === 'action-start' && entry.resource !== null) {
      this.began.set(entry.resource, entry.time);
    }
    for (const change of entry.changes) {
      const motion = change.op === 'changed' ? this.motionOf(entry, change) : null;
      if (motion === null) continue;
      this.motions.push(motion);
      this.began.set(change.id, entry.time);
    }
  }

  private motionOf(entry: LogEntry, change: LogChange): Motion | null {
    const from = pointOf(this.running.get(change.id)?.position);
    const to = motionTarget(entry, change);
    if (from === null || to === null || (from.x === to.x && from.y === to.y)) return null;
    const end = this.timeline.at(entry.time);
    const start = this.timeline.startAt(this.beganAt(entry, change));
    return { id: change.id, from, to, start: Math.min(start, end), end };
  }

  /** An action not seen starting here began in an earlier advance: it moves from this one's first game time. */
  private beganAt(entry: LogEntry, change: LogChange): number {
    const own = entry.resource === change.id && MOVES_OWN.has(entry.kind);
    return this.began.get(change.id) ?? (own ? this.timeline.start : entry.time);
  }
}

function recordActedUpon(entry: LogEntry, timeline: Timeline, acted: ActedUpon[]): void {
  const type = entry.loggedEffect?.type ?? '';
  const from = timeline.markedFrom(entry.time);
  if (entry.resource !== null && entry.kind === 'effect')
    acted.push({ id: entry.resource, type, from });
  for (const target of entry.actedUpon ?? []) acted.push({ id: target.resource, type, from });
}

/** Places an advance's playable entries on its playing time, from the state just before it. */
export function planAdvance(before: ReadonlyMap<string, Resource>, advance: Advance): AdvancePlan {
  const timeline = new Timeline(advance.entries);
  const running = new Map(before);
  const recorder = new MotionRecorder(timeline, running);
  const actedUpon: ActedUpon[] = [];
  const timed: Timed[] = [];
  for (const entry of advance.entries) {
    if (!PLAYABLE.has(entry.kind)) continue;
    recordActedUpon(entry, timeline, actedUpon);
    recorder.record(entry);
    applyEntry(running, entry);
    timed.push({ entry, at: timeline.at(entry.time) });
  }
  timed.sort((first, second) => first.at - second.at); // stable: log order within a moment
  return { before, after: running, timed, motions: recorder.motions, actedUpon };
}

/**
 * The resources to draw `progress` (0 to 1) through the advance: the entries whose moment has come
 * are applied (what is created is there from its moment, what is destroyed is gone from its),
 * and what is moving is on its segment. At 1 it is the state after the advance.
 */
export function resourcesAt(plan: AdvancePlan, progress: number): Map<string, Resource> {
  if (progress >= 1) return new Map(plan.after);
  const shown = new Map(plan.before);
  for (const { entry, at } of plan.timed) {
    if (at > progress) break;
    applyEntry(shown, entry);
  }
  for (const motion of plan.motions) {
    const resource = shown.get(motion.id);
    if (resource === undefined || progress < motion.start || progress >= motion.end) continue;
    const progressFraction = (progress - motion.start) / (motion.end - motion.start);
    shown.set(motion.id, {
      ...resource,
      position: lerpPoint(motion.from, motion.to, progressFraction),
    });
  }
  return shown;
}

/** The entities an effect has acted upon by `progress`, each to that effect's type (the last one, if several). */
export function actedUponAt(plan: AdvancePlan, progress: number): Map<string, string> {
  const acted = new Map<string, string>();
  for (const { id, type, from } of plan.actedUpon) {
    if (from <= progress) acted.set(id, type);
  }
  return acted;
}

/** The state after applying every entry of an advance at once (a snap to its end state). */
export function applyAdvance(
  before: ReadonlyMap<string, Resource>,
  advance: Advance,
): Map<string, Resource> {
  const snapped = new Map(before);
  for (const entry of advance.entries) applyEntry(snapped, entry);
  return snapped;
}
