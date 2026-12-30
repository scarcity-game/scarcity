// Pure rules: which sprite an entity gets, which state it shows, which frame and how big.
import { isRemembered, type Resource } from '../resources/cache.ts';
import { actionInProgressOf } from '../resources/fields.ts';
import type {
  Anchor,
  Appearance,
  Colours,
  Overlay,
  SpriteManifest,
  SpriteState,
  StateFrames,
} from './manifest.ts';
import { mix, phaseOf } from './pick.ts';
import { stainOf, type StainLook } from './stain.ts';

export { mix, phaseOf } from './pick.ts';

/**
 * What an entity is drawn as: its appearance's sprite, a dead creature's remains (one pose of the dead
 * creature's category, turned and tinted), a stain (one splat, turned and tinted), or a plain disc.
 */
export type Look =
  | { kind: 'sprite'; appearance: Appearance }
  | { kind: 'remains'; remains: RemainsLook }
  | { kind: 'stain'; stain: StainLook }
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

/** The smallest radius a stash is drawn with: its item is to be told from others, among creatures of about this size. */
export const MIN_STASH_RADIUS = 0.3;

/** The drawn radius: the entity's own, never below the smallest; an entity without a radius gets that. */
export function drawnRadius(entity: Resource): number {
  const least = entity.prototype === 'stash' ? MIN_STASH_RADIUS : MIN_RADIUS;
  return typeof entity.radius === 'number' ? Math.max(entity.radius, least) : least;
}

/** The sprite grid is 32 units wide, its circle of radius 16 is the entity's radius. */
export function spriteScale(entity: Resource, grid = 32): number {
  return drawnRadius(entity) / (grid / 2);
}

function prototypeOf(entity: Resource): string | null {
  return typeof entity.prototype === 'string' && entity.prototype !== '' ? entity.prototype : null;
}

/** The type of the action the entity has in progress, or null if it has none; a remembered one shows none. */
function actionTypeOf(entity: Resource): string | null {
  return isRemembered(entity) ? null : (actionInProgressOf(entity)?.type ?? null);
}

/** Whether it is seen to be asleep (docs/actions.md, "Dormant mobs"): never of a remembered one, which may have woken. */
export function isAsleep(entity: Resource): boolean {
  return actionTypeOf(entity) === 'sleep';
}

/**
 * The appearance an entity is drawn with: the one the game writes on it (docs/creatures.md, "Appearance"), or none
 * when it has none or it is not one.
 */
export function appearanceOf(entity: Resource): Appearance | undefined {
  const { appearance } = entity;
  if (typeof appearance !== 'object' || appearance === null) return undefined;
  const { category, colours, overlays } = appearance as Record<string, unknown>;
  const isAppearance =
    typeof category === 'string' &&
    typeof colours === 'object' &&
    colours !== null &&
    Array.isArray(overlays);
  return isAppearance ? (appearance as Appearance) : undefined;
}

/**
 * What an entity looks like. One with an appearance is its sprite. One without is a disc in the
 * colour of its category, when its prototype names one (`prototype: "humanoid"`), else a neutral disc.
 * A stain on a wall is drawn along it: `wallTurn` is the screen angle of the wall's face (`wallTurnAt`).
 * `gap` is called with the reason for each fallback, so the caller can report it.
 */
export function lookOf(
  entity: Resource,
  manifest: SpriteManifest,
  gap: (reason: string) => void = () => {},
  wallTurn?: number,
): Look {
  const remains = remainsOf(entity, manifest);
  if (remains !== undefined) return { kind: 'remains', remains };
  const stain = stainOf(entity, manifest, wallTurn);
  if (stain !== undefined) return { kind: 'stain', stain };
  const appearance = appearanceOf(entity);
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

/**
 * The remains of a dead creature (docs/creatures.md, "Corpses"): an entity whose prototype is in the manifest's
 * `remains` and whose appearance (the dead creature's) is of a known category. It is drawn in its stage's state of that
 * category (`bones` falls back to `dead`, `dead` to the first idle frame, lying on its side), one
 * pose and one turn picked by its id so it stays put, its colours tinted for the stage. Undefined for anything else.
 */
export function remainsOf(entity: Resource, manifest: SpriteManifest): RemainsLook | undefined {
  const dead = deadOf(entity, manifest);
  if (dead === undefined) return undefined;
  const { remains, appearance, states } = dead;
  const wanted = remains.state === 'bones' && states.bones === undefined ? 'dead' : remains.state;
  const poses = states[wanted];
  const tinted = Object.fromEntries(
    Object.entries(appearance.colours).map(([slot, colour]) => [
      slot,
      mix(colour, remains.tint.colour, remains.tint.amount),
    ]),
  );
  const colours = { ...tinted, ...remains.colours };
  // A category with no remains poses lies down in its first idle (or static) frame.
  if (poses === undefined)
    return { frame: (states.idle ?? states.static!).frames[0]!, turn: 90, colours };
  const hash = phaseOf(entity.id, 0x7fffffff);
  return {
    frame: poses.frames[hash % poses.frames.length]!,
    turn: Math.floor(hash / 7) % 360,
    colours,
  };
}

/** A remains entity's stage (`remains`), and the appearance and category states of the creature it was. */
function deadOf(entity: Resource, manifest: SpriteManifest) {
  const stage = prototypeOf(entity);
  const remains = stage === null ? undefined : manifest.remains[stage];
  const appearance = remains === undefined ? undefined : appearanceOf(entity);
  const category = appearance === undefined ? undefined : manifest.categories[appearance.category];
  if (remains === undefined || appearance === undefined || category === undefined) return undefined;
  return { remains, appearance, states: category.states };
}

const MOVING_ACTIONS: ReadonlySet<string> = new Set(['step', 'fly']);
const IDLE_ACTIONS: ReadonlySet<string> = new Set(['wait', 'sleep', 'decay', 'arrive']);

/**
 * The state an entity shows: `acted-upon` when an effect of the advance on screen has it as its
 * target (from the log), else `moving` for a `step` or `fly` in progress, `acting` for any
 * other action that is not a wait or sleep, else `idle` (from `actionInProgress`). A category without
 * the state shows `idle`, or its only state (`static`).
 */
export function stateOf(
  entity: Resource,
  isActedUpon: boolean,
  states: Partial<Record<SpriteState, unknown>>,
): SpriteState {
  const wanted = wantedState(entity, isActedUpon);
  if (wanted in states) return wanted;
  return 'idle' in states ? 'idle' : 'static';
}

function wantedState(entity: Resource, isActedUpon: boolean): SpriteState {
  if (isActedUpon) return 'acted-upon';
  const type = actionTypeOf(entity);
  if (type === null || IDLE_ACTIONS.has(type)) return 'idle';
  return MOVING_ACTIONS.has(type) ? 'moving' : 'acting';
}

/** The frame (index into `frames`) showing at `clockMs`; `phaseMs` shifts one entity against the others. */
export function frameIndex(state: StateFrames, clockMs: number, phaseMs = 0): number {
  const count = state.frames.length;
  if (count <= 1 || state.frameMs <= 0) return 0;
  return Math.floor((clockMs + phaseMs) / state.frameMs) % count;
}

/** The frame (index into `frames`) of a state that isn't animated: one of its shapes, picked by the entity's id so it stays put. */
export function stillFrameIndex(state: StateFrames, id: string): number {
  return phaseOf(id, state.frames.length);
}

/** Where one copy of an overlay goes on a frame: its symbol and SVG transform, and the transform of its quality mark. */
export interface OverlayPlacement {
  symbol: string;
  transform: string | undefined;
  /** Where a quality mark goes, in the same space as the overlay's own transform; absent when the overlay has no `mark`. */
  markTransform?: string;
}

/**
 * Where an overlay goes on a frame with these anchors: one placement for an unanchored overlay, else one for each
 * anchor it hangs on that the frame has (a pair of gloves is two), in the order it names them; none when the frame
 * has none of them.
 */
export function overlayPlacements(
  overlay: Overlay,
  anchors: Readonly<Record<string, Anchor>>,
): OverlayPlacement[] {
  if (typeof overlay === 'string') return [{ symbol: overlay, transform: undefined }];
  return [overlay.anchor].flat().flatMap((name) => {
    const anchor = anchors[name];
    if (anchor === undefined) return [];
    const deg = (anchor[2] ?? 0) - (overlay.at[2] ?? 0);
    const turn = deg === 0 ? '' : ` rotate(${deg})`;
    const transform = `translate(${anchor[0]} ${anchor[1]})${turn} translate(${-overlay.at[0]} ${-overlay.at[1]})`;
    return [
      {
        symbol: overlay.symbol,
        transform,
        ...(overlay.mark === undefined
          ? {}
          : { markTransform: `${transform} translate(${overlay.mark[0]} ${overlay.mark[1]})` }),
      },
    ];
  });
}

/** Where an effect's icon goes when no frame anchor says: above the middle. */
export const DEFAULT_IMPACT: Anchor = [0, -8];

/** The icon (symbol and colours) for an effect type: its kind's, or the default kind's. */
export function effectIcon(manifest: SpriteManifest, type: string) {
  const { kinds, types } = manifest.effects;
  return kinds[types[type] ?? manifest.effects.default]!;
}
