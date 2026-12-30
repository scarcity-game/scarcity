import { Listeners } from '../listeners.ts';
import type { LogEntry } from '../log/types.ts';
import type { Resource } from '../resources/cache.ts';
import {
  actedUponAt,
  advanceProgress,
  applyAdvance,
  DEFAULT_ANIMATION_MS,
  planAdvance,
  SKIP_ANIMATION,
  resourcesAt,
  splitAdvances,
  type Advance,
  type AdvancePlan,
} from './animation.ts';

type Resources = ReadonlyMap<string, Resource>;

/** What to draw now: the resources (animated while busy) and the entities whose action is playing. */
export interface Frame {
  resources: Resources;
  /** The entities an effect of the playing advance has acted upon so far. */
  actedUpon: ReadonlyMap<string, string>;
}

export interface AnimatorOptions {
  /** How long an advance plays (wall ms), read as each advance starts; `SKIP_ANIMATION` (0) snaps. Default `DEFAULT_ANIMATION_MS`. */
  duration?: () => number;
  /** How long to show the old state while waiting for the log entries of a change (wall ms). */
  holdMs?: number;
  /** Whether a backlog snaps (see the class), read each time an advance is about to start. Default: never. */
  skipBacklog?: () => boolean;
}

const NOTHING: ReadonlyMap<string, string> = new Map();

interface Playing {
  startedAt: number;
  duration: number;
  plan: AdvancePlan;
}

/**
 * Plays the advances of one area, one at a time and each for the same wall time
 * (its entries placed on it by game time, `planAdvance`), on top
 * of the state the viewer was looking at (`base`). While idle the area is what
 * the store holds (the truth). Nothing here reads a clock: callers pass `now`.
 *
 * - `hold(truth, now)`: a change was announced; keep showing `truth` (the
 *   state before it) until the log entries that explain it arrive, or `holdMs`.
 * - `letGo()`: the log was read and has none to play (they are hidden): stop holding.
 * - `push(entries, truth, now)`: new log entries. Each `intent` starts an advance.
 * - `tick(now)` moves the advance on; `frame(truth, now)` is what to draw.
 *
 * An advance arriving mid-animation waits in the queue and plays in turn.
 * With `skipBacklog` on, when more than one waits the older ones snap to their
 * end state (skipped, not sped up).
 */
export class AreaAnimator {
  private base: Resources | null = null;
  private heldUntil: number | null = null;
  private playing: Playing | null = null;
  private queue: Advance[] = [];
  private skippedCount = 0;
  private readonly duration: () => number;
  private readonly holdMs: number;
  private readonly skipBacklog: () => boolean;
  private readonly listeners = new Listeners();

  constructor(options: AnimatorOptions = {}) {
    this.duration = options.duration ?? (() => DEFAULT_ANIMATION_MS);
    this.holdMs = options.holdMs ?? 3000;
    this.skipBacklog = options.skipBacklog ?? (() => false);
  }

  /** True while the animator shows something other than the truth (holding, playing or queued). */
  get busy(): boolean {
    return this.base !== null;
  }

  /** Whether more waits than the advance playing: a queued one, or log entries still to come. */
  get behind(): boolean {
    return this.queue.length > 0 || (this.busy && this.playing === null);
  }

  /** How many advances snapped to their end state instead of playing. */
  get skipped(): number {
    return this.skippedCount;
  }

  /** Advances waiting to play behind the current one (the ones that will snap are not counted). */
  get queued(): number {
    return this.skipBacklog() ? Math.min(this.queue.length, 1) : this.queue.length;
  }

  subscribe = this.listeners.subscribe;

  hold(truth: Resources, now: number): void {
    if (this.base === null) {
      this.base = truth;
      this.emit();
    }
    if (this.playing === null && this.queue.length === 0) this.heldUntil = now + this.holdMs;
  }

  letGo(): void {
    if (this.heldUntil === null || this.playing !== null || this.queue.length > 0) return;
    this.release();
    this.emit();
  }

  push(entries: readonly LogEntry[], truth: Resources, now: number): void {
    const advances = splitAdvances(entries);
    if (advances.length === 0) return;
    if (this.base === null) this.base = truth;
    this.heldUntil = null;
    this.queue.push(...advances);
    if (this.playing === null) this.startNext(now);
    this.emit();
  }

  tick(now: number): void {
    const [busy, behind] = [this.busy, this.behind];
    while (this.playing !== null && now - this.playing.startedAt >= this.playing.duration) {
      this.finishAdvance();
    }
    if (this.isHoldOver(now)) this.release();
    if (busy !== this.busy || behind !== this.behind) this.emit();
  }

  /** Whether the entries waited for didn't come in time. */
  private isHoldOver(now: number): boolean {
    const isHolding = this.playing === null && this.base !== null;
    return isHolding && this.heldUntil !== null && now >= this.heldUntil;
  }

  frame(truth: Resources, now: number): Frame {
    const { base, playing } = this;
    if (base === null) return { resources: truth, actedUpon: NOTHING };
    if (playing === null) return { resources: base, actedUpon: NOTHING };
    const progress = advanceProgress(playing.startedAt, now, playing.duration);
    return {
      resources: resourcesAt(playing.plan, progress),
      actedUpon: actedUponAt(playing.plan, progress),
    };
  }

  /** Forget everything (the area changed): back to showing the truth. */
  reset(): void {
    this.release();
    this.skippedCount = 0;
    this.emit();
  }

  private release(): void {
    this.base = null;
    this.heldUntil = null;
    this.playing = null;
    this.queue = [];
  }

  /** Starts the next queued advance that plays; snapped ones (a backlog, when skipping) are applied on the way. Idle when none. */
  private startNext(now: number): void {
    for (;;) {
      const next = this.queue.shift();
      if (next === undefined || this.base === null) {
        this.playing = null;
        this.base = null;
        return;
      }
      const snap = this.snaps();
      if (snap || !next.playable) {
        if (snap && next.playable) this.skippedCount += 1;
        this.base = applyAdvance(this.base, next);
        continue;
      }
      this.playing = {
        startedAt: now,
        duration: this.duration(),
        plan: planAdvance(this.base, next),
      };
      return;
    }
  }

  /** Whether the advance just taken off the queue snaps: animation is off, or it is a backlog and skipping is on. */
  private snaps(): boolean {
    return !(this.duration() > SKIP_ANIMATION) || (this.queue.length > 0 && this.skipBacklog());
  }

  /** The playing advance is over: on to the next advance, or to the truth. */
  private finishAdvance(): void {
    const playing = this.playing!;
    this.base = playing.plan.after;
    this.playing = null;
    this.startNext(playing.startedAt + playing.duration);
  }

  private emit(): void {
    this.listeners.notify();
  }
}
