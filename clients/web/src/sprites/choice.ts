// Pure rules: which sprite an entity gets, which state it shows, which frame and how big.
import type { Resource } from '../resources/cache.ts';
import type { Anchor, Appearance, Colours, Overlay, SpriteManifest, SpriteState, StateFrames } from './manifest.ts';

/**
 * What an entity is drawn as: its appearance's sprite, a dead creature's remains (one pose of the dead
 * creature's category, turned and tinted), or a plain disc.
 */
export type Look =
  | { kind: 'sprite'; appearance: Appearance }
  | { kind: 'remains'; remains: RemainsLook }
  | { kind: 'disc'; color: string };

/** A dead creature's remains as drawn: one frame of its category, turned `turn` degrees, in `colours`. */
export interface RemainsLook {
  frame: string;
  turn: number;
  colours: Colours;
}

/** Colour of the disc for a category the manifest does not know (or no prototype at all). */
export const NEUTRAL_COLOR = '#8a8a8a';

/** A prototype that has no sprite on purpose (the client draws the arriving entity's own instead). */
const NO_SPRITE: ReadonlySet<string> = new Set(['placeholder']);

/** The smallest radius a sprite is drawn with (world units, m): a pebble (0.015 m) stays visible. */
export const MIN_RADIUS = 0.15;

/** The drawn radius: the entity's own, never below `MIN_RADIUS`; an entity without a radius gets the minimum. */
export function drawnRadius(radius: unknown): number {
  return typeof radius === 'number' && radius > MIN_RADIUS ? radius : MIN_RADIUS;
}

/** The sprite grid is 32 units wide, its circle of radius 16 is the entity's radius. */
export function spriteScale(radius: unknown, grid = 32): number {
  return drawnRadius(radius) / (grid / 2);
}

function prototypeOf(entity: Resource): string | null {
  return typeof entity.prototype === 'string' && entity.prototype !== '' ? entity.prototype : null;
}

/**
 * The appearance an entity is drawn with: its prototype's default appearance from the manifest, or none.
 * (The game will give an entity its own appearance, varied from its prototype's; that would go first here.)
 */
export function appearanceOf(entity: Resource, manifest: SpriteManifest): Appearance | undefined {
  const prototype = prototypeOf(entity);
  return prototype === null ? undefined : manifest.appearances[prototype];
}

/**
 * What an entity looks like. One with an appearance is its sprite. One without is a disc in the
 * colour of its category, when its prototype names one (`prototype: "humanoid"`), else a neutral disc.
 * `gap` is called with the reason for each fallback, so the caller can report it.
 */
export function lookOf(
  entity: Resource,
  manifest: SpriteManifest,
  gap: (reason: string) => void = () => {},
): Look {
  const remains = remainsOf(entity, manifest);
  if (remains !== undefined) return { kind: 'remains', remains };
  const appearance = appearanceOf(entity, manifest);
  if (appearance !== undefined && manifest.categories[appearance.category] !== undefined) {
    return { kind: 'sprite', appearance };
  }
  return { kind: 'disc', color: discColor(prototypeOf(entity), appearance, manifest, gap) };
}

function discColor(
  prototype: string | null,
  appearance: Appearance | undefined,
  manifest: SpriteManifest,
  gap: (reason: string) => void,
): string {
  if (prototype !== null && NO_SPRITE.has(prototype)) return NEUTRAL_COLOR;
  if (appearance !== undefined) {
    gap(`unknown sprite category "${appearance.category}" (prototype "${prototype}")`);
    return NEUTRAL_COLOR;
  }
  const named = prototype === null ? undefined : manifest.categories[prototype];
  if (named !== undefined) {
    gap(`no appearance for prototype "${prototype}"; drawing its category's disc`);
    return named.fallbackColor;
  }
  gap(`no appearance for prototype "${prototype ?? ''}"; drawing a neutral disc`);
  return NEUTRAL_COLOR;
}

/** `hex` (#rrggbb) mixed toward `toward` by `amount` (0..1); content/sprites mixes the same way (`scripts/lib.mjs`). */
export function mix(hex: string, toward: string, amount: number): string {
  const ch = (h: string, i: number) => parseInt(h.slice(i, i + 2), 16);
  return `#${[1, 3, 5]
    .map((i) => Math.round(ch(hex, i) + (ch(toward, i) - ch(hex, i)) * amount).toString(16).padStart(2, '0'))
    .join('')}`;
}

/**
 * The remains of a dead creature (docs/resources.md, "Corpses"): an entity whose prototype is in the manifest's
 * `remains` and whose `of` names a prototype with an appearance. It is drawn in its stage's state of that
 * appearance's category (`bones` falls back to `dead`, `dead` to the first idle frame, lying on its side), one
 * pose and one turn picked by its id so it stays put, its colours tinted for the stage. Undefined for anything else.
 */
export function remainsOf(entity: Resource, manifest: SpriteManifest): RemainsLook | undefined {
  const dead = deadOf(entity, manifest);
  if (dead === undefined) return undefined;
  const { remains, appearance, states } = dead;
  const wanted = remains.state === 'bones' && states.bones === undefined ? 'dead' : remains.state;
  const poses = states[wanted];
  const tinted = Object.fromEntries(
    Object.entries(appearance.colours).map(([slot, colour]) => [slot, mix(colour, remains.tint.colour, remains.tint.amount)]),
  );
  const colours = { ...tinted, ...remains.colours };
  // A category with no remains poses lies down in its first idle (or static) frame.
  if (poses === undefined) return { frame: (states.idle ?? states.static!).frames[0]!, turn: 90, colours };
  const hash = phaseOf(entity.id, 0x7fffffff);
  return { frame: poses.frames[hash % poses.frames.length]!, turn: Math.floor(hash / 7) % 360, colours };
}

/** A remains entity's stage (`remains`), and the appearance and category states of the creature it was. */
function deadOf(entity: Resource, manifest: SpriteManifest) {
  const stage = prototypeOf(entity);
  const remains = stage === null ? undefined : manifest.remains[stage];
  const appearance = typeof entity.of === 'string' ? manifest.appearances[entity.of] : undefined;
  const category = appearance === undefined ? undefined : manifest.categories[appearance.category];
  if (remains === undefined || appearance === undefined || category === undefined) return undefined;
  return { remains, appearance, states: category.states };
}

const MOVING_ACTIONS: ReadonlySet<string> = new Set(['step', 'fly']);
const IDLE_ACTIONS: ReadonlySet<string> = new Set(['wait', 'decay', 'arrive']);

/**
 * The state an entity shows: `acted-upon` when an effect of the advance on screen has it as its
 * target (from the log), else `moving` for a `step` or `fly` in progress, `acting` for any
 * other action that is not a wait, else `idle` (from `actionInProgress`). A category without
 * the state shows `idle`, or its only state (`static`).
 */
export function stateOf(
  entity: Resource,
  actedUpon: ReadonlyMap<string, string> | undefined,
  states: Partial<Record<SpriteState, unknown>>,
): SpriteState {
  const wanted = wantedState(entity, actedUpon);
  if (wanted in states) return wanted;
  return 'idle' in states ? 'idle' : 'static';
}

function wantedState(entity: Resource, actedUpon: ReadonlyMap<string, string> | undefined): SpriteState {
  if (actedUpon?.has(entity.id)) return 'acted-upon';
  const action = entity.actionInProgress as { type?: unknown } | undefined;
  const type = typeof action?.type === 'string' ? action.type : null;
  if (type === null || IDLE_ACTIONS.has(type)) return 'idle';
  return MOVING_ACTIONS.has(type) ? 'moving' : 'acting';
}

/** The frame (index into `frames`) showing at `clockMs`; `phaseMs` shifts one entity against the others. */
export function frameIndex(state: StateFrames, clockMs: number, phaseMs = 0): number {
  const count = state.frames.length;
  if (count <= 1 || state.frameMs <= 0) return 0;
  return Math.floor((clockMs + phaseMs) / state.frameMs) % count;
}

/** A stable offset in `[0, spanMs)` from an id, so entities of one category do not step in unison. */
export function phaseOf(id: string, spanMs: number): number {
  let hash = 0;
  for (const ch of id) hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
  return hash % Math.max(1, spanMs);
}

/** Where an overlay goes on a frame with these anchors: its symbol and SVG transform, or null when it hangs on an anchor the frame lacks. */
export function overlayPlacement(
  overlay: Overlay,
  anchors: Readonly<Record<string, Anchor>>,
): { symbol: string; transform: string | undefined } | null {
  if (typeof overlay === 'string') return { symbol: overlay, transform: undefined };
  const a = anchors[overlay.anchor];
  if (a === undefined) return null;
  const deg = (a[2] ?? 0) - (overlay.at[2] ?? 0);
  const turn = deg === 0 ? '' : ` rotate(${deg})`;
  return {
    symbol: overlay.symbol,
    transform: `translate(${a[0]} ${a[1]})${turn} translate(${-overlay.at[0]} ${-overlay.at[1]})`,
  };
}

/** Where an effect's icon goes when no frame anchor says: above the middle. */
export const DEFAULT_IMPACT: Anchor = [0, -8];

/** The icon (symbol and colours) for an effect type: its kind's, or the default kind's. */
export function effectIcon(manifest: SpriteManifest, type: string) {
  const { kinds, types } = manifest.effects;
  return kinds[types[type] ?? manifest.effects.default]!;
}
