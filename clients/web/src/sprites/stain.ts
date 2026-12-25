// Pure rules for drawing a stain (docs/creatures.md, "Stains"): which splat, which way, how big and in what colour.
import type { Resource } from '../resources/cache.ts';
import { mix, phaseOf } from './pick.ts';
import type { Colours, SpriteManifest } from './manifest.ts';

/** A stain as drawn: a `splat` frame, turned, scaled on each axis (the x axis is the way the blood flew), at an opacity. */
export interface StainLook {
  frame: string;
  /** Degrees, clockwise on screen: the splat's +x turned to the way the blood flew (or along its wall). */
  turn: number;
  /** Scale along the splat's x axis and its y axis (a negative y mirrors it), the sprite grid to world units. */
  scaleX: number;
  scaleY: number;
  colours: Colours;
  opacity: number;
}

/** The radius of a splat's main pool on the 32-unit grid: the stain's `radius` is drawn that big. */
export const SPLAT_POOL = 10;

/** How flat a splat on a wall is drawn across the wall's face, against its length. */
export const ON_WALL = 0.35;

/** The blood colour drawn for a stain with no `bloodColor` the manifest knows. */
const DEFAULT_BLOOD = 'red';

/**
 * How a stain is drawn, or undefined when its prototype is not a stain stage of the manifest. Its id picks its
 * splat, its size (0.8-1.2 times its radius), its stretch along the way the blood flew (1-1.5), whether it is
 * mirrored and a small shift of its colour (lighter or darker, a little browner), so a pile of splats looks
 * messy while each one stays put. It points the way its `direction` says (radians from the world's x axis), or
 * a way its id picks; on a wall (`wallTurn`, the screen angle of the wall's face, from `wallTurnAt`) it lies
 * along the wall, flattened.
 */
export function stainOf(
  entity: Resource,
  manifest: SpriteManifest,
  wallTurn?: number,
): StainLook | undefined {
  const stage =
    typeof entity.prototype === 'string' ? manifest.stains.stages[entity.prototype] : undefined;
  const splats = manifest.categories[manifest.stains.category]?.states.splat;
  if (stage === undefined || splats === undefined) return undefined;
  const hash = scrambled(phaseOf(entity.id, 0x7fffffff));
  function pick(shift: number, span: number): number {
    return Math.floor(hash / 2 ** shift) % span;
  }
  const size = scaleOf(entity, 0.8 + pick(4, 41) / 100);
  const stretch = 1 + pick(10, 51) / 100;
  const mirror = pick(16, 2) === 0 ? 1 : -1;
  const blood = shifted(bloodOf(entity, manifest), pick(17, 17) - 8, pick(22, 10) / 100);
  const frame = splats.frames[hash % splats.frames.length]!;
  const flattened = wallTurn === undefined ? 1 : ON_WALL;
  return {
    frame,
    turn: wallTurn ?? turnOf(entity, pick(2, 360)),
    scaleX: size * stretch,
    scaleY: size * flattened * mirror,
    colours: coloursOf(blood, stage),
    opacity: stage.opacity,
  };
}

/** World units per unit of the splat's grid, for a stain drawn `spread` times its radius. */
function scaleOf(entity: Resource, spread: number): number {
  return (spread * (typeof entity.radius === 'number' ? entity.radius : 0.1)) / SPLAT_POOL;
}

/** `blood` tinted and outlined as its stage of ageing is. */
function coloursOf(blood: string, stage: SpriteManifest['stains']['stages'][string]): Colours {
  const tinted = mix(blood, stage.tint.colour, stage.tint.amount);
  return { blood: tinted, outline: mix(tinted, stage.outline.colour, stage.outline.amount) };
}

/** `hash` with its bits mixed (murmur3's finaliser), so ids that differ only at the end differ in every pick. */
function scrambled(hash: number): number {
  let result = hash;
  result = Math.imul(result ^ (result >>> 16), 0x85ebca6b);
  result = Math.imul(result ^ (result >>> 13), 0xc2b2ae35);
  return (result ^ (result >>> 16)) >>> 0;
}

function bloodOf(entity: Resource, manifest: SpriteManifest): string {
  const { bloodColors } = manifest.stains;
  const named = typeof entity.bloodColor === 'string' ? bloodColors[entity.bloodColor] : undefined;
  return named ?? bloodColors[DEFAULT_BLOOD] ?? '#8e1212';
}

/** `hex` made lighter (`light` > 0) or darker (< 0) by `light` percent, and browner by `brown` (0..1). */
function shifted(hex: string, light: number, brown: number): string {
  const lit = mix(hex, light >= 0 ? '#ffffff' : '#000000', Math.abs(light) / 100);
  return mix(lit, '#5a3018', brown * 0.3);
}

/** The screen angle (degrees, clockwise) of the way the blood flew: its `direction`, else `fallback`. */
function turnOf(entity: Resource, fallback: number): number {
  return typeof entity.direction === 'number' ? (-entity.direction * 180) / Math.PI : fallback;
}

interface Point {
  x: number;
  y: number;
}

/**
 * The screen angle (degrees, clockwise) of the edge of `polygon` (world points) nearest `at`: a stain on a wall
 * is drawn along that face. Undefined for a polygon with no edge.
 */
export function wallTurnAt(at: Point, polygon: readonly Point[]): number | undefined {
  let best: { distance: number; turn: number } | undefined;
  for (let i = 0; i < polygon.length; i++) {
    const start = polygon[i]!;
    const end = polygon[(i + 1) % polygon.length]!;
    if (start.x === end.x && start.y === end.y) continue;
    const distance = distanceToSegment(at, start, end);
    if (best === undefined || distance < best.distance) {
      best = { distance, turn: (-Math.atan2(end.y - start.y, end.x - start.x) * 180) / Math.PI };
    }
  }
  return best?.turn;
}

function distanceToSegment(point: Point, segmentStart: Point, segmentEnd: Point): number {
  const [dx, dy] = [segmentEnd.x - segmentStart.x, segmentEnd.y - segmentStart.y];
  const fraction = Math.max(
    0,
    Math.min(
      1,
      ((point.x - segmentStart.x) * dx + (point.y - segmentStart.y) * dy) / (dx * dx + dy * dy),
    ),
  );
  return Math.hypot(
    point.x - (segmentStart.x + fraction * dx),
    point.y - (segmentStart.y + fraction * dy),
  );
}
