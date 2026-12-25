// The geometry of the steps the player's controls ask for (`docs/action-types.md`, `step`), in world units (y up).
import type { Point } from '../../components/shapes.ts';

/** How far one arrow key steps, in metres. */
export const KEY_STEP = 1;

const ARROW_DIRECTIONS: Readonly<Record<string, Point>> = {
  ArrowLeft: { x: -1, y: 0 },
  ArrowRight: { x: 1, y: 0 },
  ArrowUp: { x: 0, y: 1 },
  ArrowDown: { x: 0, y: -1 },
};

export function isArrowKey(key: string): boolean {
  return key in ARROW_DIRECTIONS;
}

/** The point `KEY_STEP` from `from` in the arrow's direction (up is north); null for another key. */
export function arrowTarget(key: string, from: Point): Point | null {
  const dir = ARROW_DIRECTIONS[key];
  return dir ? { x: from.x + dir.x * KEY_STEP, y: from.y + dir.y * KEY_STEP } : null;
}

export function apart(one: Point, other: Point): number {
  return Math.hypot(other.x - one.x, other.y - one.y);
}

/** `target`, or the point `limit` metres on the way to it when it is further; null when that is no step at all. */
export function toward(from: Point, target: Point, limit: number): Point | null {
  const length = apart(from, target);
  if (!(length > 0 && limit > 0)) return null;
  if (length <= limit) return target;
  const share = limit / length;
  return { x: from.x + (target.x - from.x) * share, y: from.y + (target.y - from.y) * share };
}

/** Metres from `from` along `legs`. */
export function lengthOf(from: Point, legs: readonly Point[]): number {
  let length = 0;
  let at = from;
  for (const end of legs) {
    length += apart(at, end);
    at = end;
  }
  return length;
}
