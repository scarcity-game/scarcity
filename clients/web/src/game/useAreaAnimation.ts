import { useEffect, useMemo, useRef, useState } from 'react';
import type { LogEntry } from '../log/types.ts';
import type { Resource } from '../resources/cache.ts';
import { AreaAnimator, type Frame } from './animator.ts';
import { PREFS } from '../prefs/catalogue.ts';
import { readPreference } from '../prefs/store.ts';

type Resources = ReadonlyMap<string, Resource>;

/** How often the view redraws while an animation runs (wall ms). */
export const FRAME_MS = 33;

export interface AreaAnimation {
  /** A change batch with this `logSeq` is about to be applied to the store: keep the old state up until its log entries arrive. */
  hold(truth: Resources, logSeq: number): void;
  /** The log has been read through `seq`: with nothing to play for the held change, show the truth. */
  readTo(seq: number, entries: readonly LogEntry[], truth: Resources): void;
  /** The log now holds these entries (the whole log, newest last). Only entries after the log was first read play. */
  follow(entries: readonly LogEntry[], truth: Resources): void;
  /** Whether something other than the truth is on the map: an advance plays, or is waited for. */
  isBusy(): boolean;
  /** Whether more than the advance playing is still to be shown. */
  isBehind(): boolean;
  /** Moves the running advance on to now. */
  tick(): void;
  /** What to draw: the truth, or the truth's older state with the running advance on it. */
  frame(truth: Resources): Frame;
}

/** An animator that reads the viewer's preferences as it goes, so a change applies at once. */
function newAnimator(): AreaAnimator {
  return new AreaAnimator({
    skipBacklog: () => readPreference(PREFS.skipBacklog),
    duration: () => readPreference(PREFS.animationDuration),
  });
}

/** How far the view has taken the log: whether a change batch armed it, the newest entry seen, the held change. */
interface Cursor {
  armed: boolean;
  seen: number;
  heldSeq: number;
}

function newCursor(): Cursor {
  return { armed: false, seen: 0, heldSeq: 0 };
}

interface Wiring {
  areaId: string;
  animator: AreaAnimator;
  cursor: { current: Cursor };
  now: { current: () => number };
}

/**
 * Wires an `AreaAnimator` to a view, which is drawn anew when an animation begins, falls behind or ends; the map draws
 * the frames between (`useAnimationFrame`). Works out which log entries are new. The history read when the view
 * opens (and anything before the first change batch) is never animated.
 * `now` is the wall clock, injected so a test can drive it.
 */
export function useAreaAnimation(areaId: string, now: () => number = Date.now): AreaAnimation {
  const [animator] = useState(newAnimator);
  const cursorRef = useRef(newCursor());
  const nowRef = useRef(now);
  nowRef.current = now;
  const [, setState] = useState('');
  useEffect(
    () => animator.subscribe(() => setState(`${animator.busy} ${animator.behind}`)),
    [animator],
  );

  useEffect(() => {
    cursorRef.current = newCursor();
    animator.reset();
  }, [animator, areaId]);

  return useMemo(
    () => animationOf({ areaId, animator, cursor: cursorRef, now: nowRef }),
    [areaId, animator],
  );
}

/** What to draw now, redrawn every `FRAME_MS` while the animation is busy. */
export function useAnimationFrame(animation: AreaAnimation, truth: Resources): Frame {
  const busy = animation.isBusy();
  const [, setFrameNo] = useState(0);
  useEffect(() => {
    if (!busy) return;
    const id = setInterval(() => {
      animation.tick();
      setFrameNo((frame) => frame + 1);
    }, FRAME_MS);
    return () => clearInterval(id);
  }, [animation, busy]);
  return animation.frame(truth);
}

function animationOf({ areaId, animator, cursor, now }: Wiring): AreaAnimation {
  function follow(entries: readonly LogEntry[], truth: Resources) {
    const fresh = freshEntries(entries, cursor.current);
    if (fresh.length > 0) animator.push(fresh, truth, now.current());
  }

  return {
    hold(truth, logSeq) {
      if (!truth.has(areaId)) return;
      cursor.current.armed = true;
      cursor.current.heldSeq = Math.max(cursor.current.heldSeq, logSeq);
      animator.hold(truth, now.current());
    },
    follow,
    readTo(seq, entries, truth) {
      if (seq < cursor.current.heldSeq) return;
      follow(entries, truth);
      animator.letGo();
    },
    isBusy: () => animator.busy,
    isBehind: () => animator.behind,
    tick: () => animator.tick(now.current()),
    frame: (truth) => animator.frame(truth, now.current()),
  };
}

// The entries to play: those after the last seen one, only once a change batch armed it.
function freshEntries(entries: readonly LogEntry[], cursor: Cursor): readonly LogEntry[] {
  const newest = entries[entries.length - 1]?.seq ?? 0;
  if (newest < cursor.seen || entries.length === 0) {
    // The log was cleared or pruned: start over.
    cursor.seen = newest;
    cursor.armed = false;
    return [];
  }
  const fresh = entries.filter((entry) => entry.seq > cursor.seen);
  cursor.seen = newest;
  return cursor.armed ? fresh : [];
}
