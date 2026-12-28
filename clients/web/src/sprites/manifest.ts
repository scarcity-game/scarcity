// The sprites of content/sprites, read at build time (Vite imports): the manifest and the SVG
// sheets. Everything else in src/sprites works on these types, so tests can pass their own.
import manifestJson from '../../../../content/sprites/sprites.json';
import effects from '../../../../content/sprites/effects.svg?raw';
import items from '../../../../content/sprites/items.svg?raw';
import overlays from '../../../../content/sprites/overlays.svg?raw';

export type SpriteState =
  'idle' | 'moving' | 'acting' | 'acted-upon' | 'static' | RemainsState | 'splat';

/** The poses of a dead creature: lying (`dead`) or its skeleton (`bones`); poses to pick one of, not an animation. */
export type RemainsState = 'dead' | 'bones';

/** A named point of a frame on the 32-unit grid: [x, y] or [x, y, degrees clockwise from pointing right]. */
export type Anchor = [number, number] | [number, number, number];

export interface StateFrames {
  frames: string[];
  frameMs: number;
  /** One per frame: its named points (`impact`, `head`, `hand.main`, ...), where overlays and effects go. */
  anchors?: Record<string, Anchor>[];
}

/** A part of a category an appearance paints (the `skin`, the `primary` cloth, the `outline`, ...). */
export interface PaintSlot {
  /** What the slot colours. */
  paints: string;
  /** It fills a large area. */
  large?: boolean;
}

export interface SpriteCategory {
  /** `decal`: a mark on the floor or a wall, `splat` frames to pick one of (a stain). */
  kind: 'static' | 'animated' | 'decal';
  fallbackColor: string;
  /** Its paint slots by name: the sheets colour each through `var(--sprite-<slot>, ...)`. */
  slots: Record<string, PaintSlot>;
  states: Partial<Record<SpriteState, StateFrames>>;
}

/** A colour for each paint slot, by slot name. */
export type Colours = Record<string, string>;

/**
 * An overlay drawn where it is, or one that hangs on an anchor: moved (and turned) from `at` to the frame's anchor,
 * to each when it names several (a pair of gloves). `mark` is where, in its symbol, the quality mark of a crude,
 * fine or masterwork item goes.
 */
export type Overlay =
  string | { symbol: string; anchor: string | string[]; at: Anchor; mark?: [number, number] };

/** The mark drawn on a worn item of a quality, in its own colours. */
export interface QualityMark {
  symbol: string;
  colours: Colours;
}

/** The icons drawn on an entity an effect acts upon, by the effect's kind. */
export interface Effects {
  kinds: Record<string, { symbol: string; colours: Colours }>;
  /** An effect type (`loggedEffect.type`) to its kind; any other type is `default`. */
  types: Record<string, string>;
  default: string;
}

/**
 * What an entity is drawn as (docs/creatures.md, "Appearance"): its category's frames, painted in `colours`, with
 * `overlays` on them. The game writes it on each entity (`entity.appearance`); a corpse has its dead creature's.
 */
export interface Appearance {
  category: string;
  colours: Colours;
  overlays: string[];
  /** What it wears that is drawn, in slot order: absent or empty when nothing. */
  equipment?: Worn[];
}

/**
 * An item drawn on its wearer, or (an item's `look`) lying by itself, when `overlay` names one of the manifest's
 * `items`: in the item's own colours (the wearer's outline for any it lacks), and,
 * for an item that is not of the common quality, its `quality` (`crude`, `fine`, `masterwork`), which is marked.
 */
export interface Worn {
  overlay: string;
  colours: Colours;
  quality?: string;
}

/** A wall pattern: one tileable symbol `pattern.<name>`, repeated every `metres` in world space. */
export interface WallPattern {
  metres: number;
  fallbackColor: string;
}

/**
 * How a remains prototype (a corpse at one stage) is drawn: from its appearance (the dead creature's), in its category's
 * `state`, every colour mixed toward `tint.colour` by `tint.amount`, then `colours` (the `bone` slot) over them.
 */
export interface Remains {
  state: RemainsState;
  tint: Tint;
  colours?: Colours;
}

/** Colours mixed toward `colour` by `amount` (0: unchanged, 1: all `colour`). */
export interface Tint {
  colour: string;
  amount: number;
}

/**
 * How a stain is drawn (docs/creatures.md, "Stains"): a `splat` frame of the decal `category`, its `blood` slot the
 * colour of its `bloodColor` tinted for its stage, its `outline` slot that darkened by the stage's `outline`, at
 * the stage's `opacity`.
 */
export interface Stains {
  category: string;
  bloodColors: Record<string, string>;
  stages: Record<string, { tint: Tint; outline: Tint; opacity: number }>;
}

export interface SpriteManifest {
  grid: number;
  patterns: Record<string, WallPattern>;
  /** An area's `floor` to its pattern (docs/areas.md, "Floors"). */
  floors: Record<string, string>;
  /** A wall `material` to the pattern it is drawn with when its game maps it to none. */
  materials: Record<string, string>;
  categories: Record<string, SpriteCategory>;
  overlays: Record<string, Overlay>;
  /** The picture of an item lying by itself, by its look's `overlay`, and where in it a quality mark goes. */
  items: Record<string, { symbol: string; mark: [number, number] }>;
  /** A quality (`crude`, `fine`, `masterwork`) to the mark drawn on a worn item of it. */
  qualities: Record<string, QualityMark>;
  effects: Effects;
  /** A remains prototype (`corpse`, `rotten-corpse`, `bones`) to how it is drawn. */
  remains: Record<string, Remains>;
  /** How the stain prototypes (`blood`, `dried-blood`, `bloodstain`) are drawn. */
  stains: Stains;
}

export const manifest = manifestJson as unknown as SpriteManifest;

// Every category and pattern sheet of content/sprites, by build-time glob: a new sheet needs no change here.
const categorySheets = import.meta.glob<string>('../../../../content/sprites/categories/*.svg', {
  query: '?raw',
  import: 'default',
  eager: true,
});
const patternSheets = import.meta.glob<string>('../../../../content/sprites/patterns/*.svg', {
  query: '?raw',
  import: 'default',
  eager: true,
});

/** The category, pattern and overlay sheets as SVG text, inlined once into the page (`SpriteSheets`). */
export const sheetSources: readonly string[] = [
  ...Object.values(categorySheets),
  ...Object.values(patternSheets),
  overlays,
  items,
  effects,
];
