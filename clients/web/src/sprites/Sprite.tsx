import { Fragment, useSyncExternalStore } from 'react';
import type { Resource } from '../resources/cache.ts';
import { useSpriteClock } from './clock.ts';
import { coloursStyle } from './colours.ts';
import { ItemPicture } from './ItemPicture.tsx';
import type { StashLook } from './stashLook.ts';
import {
  DEFAULT_IMPACT,
  drawnRadius,
  effectIcon,
  frameIndex,
  lookOf,
  overlayPlacements,
  phaseOf,
  spriteScale,
  stateOf,
  stillFrameIndex,
  type Look,
  type RemainsLook,
} from './choice.ts';
import type { StainLook } from './stain.ts';
import { reportGap } from './gaps.ts';
import {
  manifest,
  sheetSources,
  type Anchor,
  type Appearance,
  type Overlay,
  type QualityMark,
  type SpriteManifest,
  type StateFrames,
  type Worn,
} from './manifest.ts';

/** The sprite sheets, once, hidden: every `<use href="#symbol">` in the page points into them. */
export function SpriteSheets() {
  return (
    <div
      aria-hidden="true"
      className="sprite-sheets"
      // The sheets are build-time content of this repo (checked by content/sprites), not user input.
      dangerouslySetInnerHTML={{ __html: sheetSources.join('') }}
    />
  );
}

const BOX = { x: -16, y: -16, width: 32, height: 32 };

const NO_ANCHORS: Readonly<Record<string, Anchor>> = {};

/**
 * A frame with the appearance's overlays and what it wears (each in the item's colours) at the frame's anchors and, when an effect acts upon the entity
 * (`effect`: its type), the effect's icon at the frame's `impact` anchor, in the effect's own colours.
 */
function Uses({
  frame,
  anchors = NO_ANCHORS,
  appearance,
  sprites,
  effect,
}: {
  frame: string;
  anchors?: Readonly<Record<string, Anchor>>;
  appearance: Appearance;
  sprites: SpriteManifest;
  effect?: string;
}) {
  return (
    <>
      <use href={`#${frame}`} {...BOX} />
      {appearance.overlays.map((name) => (
        <OverlayUse key={name} overlay={sprites.overlays[name]} anchors={anchors} />
      ))}
      {appearance.equipment?.map((worn) => (
        <WornUse key={worn.overlay} worn={worn} anchors={anchors} sprites={sprites} />
      ))}
      {effect !== undefined && <EffectUse type={effect} anchors={anchors} sprites={sprites} />}
    </>
  );
}

/** A worn item: its overlay in the item's own colours, marked when it is of a quality. */
function WornUse({
  worn,
  anchors,
  sprites,
}: {
  worn: Worn;
  anchors: Readonly<Record<string, Anchor>>;
  sprites: SpriteManifest;
}) {
  return (
    <g className="sprite-worn" style={coloursStyle(worn.colours)}>
      <OverlayUse
        overlay={sprites.overlays[worn.overlay]}
        anchors={anchors}
        quality={worn.quality === undefined ? undefined : sprites.qualities[worn.quality]}
      />
    </g>
  );
}

/**
 * An overlay at each anchor it hangs on; with a `quality`, its mark (in the quality's own colours) once, on the
 * first of them (the main hand's glove, the front foot's boot), at the overlay's `mark`.
 */
function OverlayUse({
  overlay,
  anchors,
  quality,
}: {
  overlay: Overlay | undefined;
  anchors: Readonly<Record<string, Anchor>>;
  quality?: QualityMark;
}) {
  const placements = overlay === undefined ? [] : overlayPlacements(overlay, anchors);
  return (
    <>
      {placements.map((placed) => (
        <Fragment key={placed.transform ?? placed.symbol}>
          <use href={`#${placed.symbol}`} transform={placed.transform} {...BOX} />
          {placed === placements[0] && quality !== undefined && (
            <QualityUse quality={quality} transform={placed.markTransform} />
          )}
        </Fragment>
      ))}
    </>
  );
}

/** A quality's mark, where the overlay has a place for one. */
function QualityUse({ quality, transform }: { quality: QualityMark; transform?: string }) {
  if (transform === undefined) return null;
  return (
    <g className="sprite-quality" transform={transform} style={coloursStyle(quality.colours)}>
      <use href={`#${quality.symbol}`} {...BOX} />
    </g>
  );
}

/** An effect's icon, in its own colours, on the frame's `impact` anchor. */
function EffectUse({
  type,
  anchors,
  sprites,
}: {
  type: string;
  anchors: Readonly<Record<string, Anchor>>;
  sprites: SpriteManifest;
}) {
  const icon = effectIcon(sprites, type);
  const [x, y] = anchors.impact ?? DEFAULT_IMPACT;
  return (
    <g
      className="sprite-effect"
      transform={`translate(${x} ${y})`}
      style={coloursStyle(icon.colours)}
    >
      <use href={`#${icon.symbol}`} {...BOX} />
    </g>
  );
}

function noSubscription() {
  return () => {};
}

/** The frame number now showing, the entity's own one when they aren't an animation; the component re-renders only when it changes. */
function useFrameNo(state: StateFrames, id: string): number {
  const clock = useSpriteClock();
  const animated = state.frames.length > 1 && state.frameMs > 0;
  const phase = phaseOf(id, state.frameMs * state.frames.length);
  return useSyncExternalStore(animated ? clock.subscribe : noSubscription, () =>
    animated ? frameIndex(state, clock.now(), phase) : stillFrameIndex(state, id),
  );
}

function Disc({ x, y, radius, color }: { x: number; y: number; radius: number; color: string }) {
  return (
    <circle
      className="sprite-disc"
      cx={x}
      cy={y}
      r={radius}
      fill={color}
      stroke="#231d17"
      strokeWidth={1.5}
      vectorEffect="non-scaling-stroke"
    />
  );
}

interface PlayingSpriteProps {
  entity: Resource;
  look: Extract<Look, { kind: 'sprite' }>;
  effect: string | undefined;
  x: number;
  y: number;
}

function PlayingSprite({ entity, look, effect, x, y }: PlayingSpriteProps) {
  const { appearance } = look;
  const { states } = manifest.categories[appearance.category]!;
  const state = stateOf(entity, effect !== undefined, states);
  const frames = states[state] ?? states.idle!;
  const frameNo = useFrameNo(frames, entity.id);
  const frame = frames.frames[frameNo];
  const scale = spriteScale(entity, manifest.grid);
  // Scenery that points somewhere (docs/areas.md, "Scenery"): anticlockwise from the x axis, y up.
  const turn = typeof entity.direction === 'number' ? (-entity.direction * 180) / Math.PI : 0;
  return (
    <g
      className="sprite"
      pointerEvents="none"
      data-sprite-state={state}
      transform={`translate(${x} ${y}) scale(${scale})${turn === 0 ? '' : ` rotate(${turn})`}`}
      style={coloursStyle(appearance.colours)}
    >
      <Uses
        frame={frame ?? frames.frames[0]!}
        anchors={frames.anchors?.[frameNo]}
        appearance={appearance}
        sprites={manifest}
        effect={effect}
      />
    </g>
  );
}

/** A dead creature's remains: its pose, turned, scaled to the entity's radius and tinted for its stage. */
function RemainsSprite({
  entity,
  remains,
  x,
  y,
}: {
  entity: Resource;
  remains: RemainsLook;
  x: number;
  y: number;
}) {
  const scale = spriteScale(entity, manifest.grid);
  return (
    <g
      className="sprite sprite-remains"
      pointerEvents="none"
      transform={`translate(${x} ${y}) scale(${scale}) rotate(${remains.turn})`}
      style={coloursStyle(remains.colours)}
    >
      <use href={`#${remains.frame}`} {...BOX} />
    </g>
  );
}

/**
 * A stain: its splat, turned and scaled on each axis, at its stage's opacity (on the whole group, so a splat's
 * own parts never darken each other where they overlap; splats over each other do, and their edges show through).
 */
function StainSprite({ stain, x, y }: { stain: StainLook; x: number; y: number }) {
  return (
    <g
      className="sprite sprite-stain"
      pointerEvents="none"
      opacity={stain.opacity}
      transform={`translate(${x} ${y}) rotate(${stain.turn}) scale(${stain.scaleX} ${stain.scaleY})`}
      style={coloursStyle(stain.colours)}
    >
      <use href={`#${stain.frame}`} {...BOX} />
    </g>
  );
}

interface EntitySpriteProps {
  entity: Resource;
  /** The type of the effect that acts upon it in the advance on screen; its icon shows whatever the entity's frames are. */
  effect?: string;
  /** For a stash: what it shows of its items (`stashLookOf`). */
  stash?: StashLook;
  /** Where it is drawn: SVG coordinates of its centre (world units, y flipped). */
  x: number;
  y: number;
  /** For a stain on a wall: the screen angle of the wall's face, to draw it along (`wallTurnAt`). */
  wallTurn?: number;
}

/** A stash drawn as its most interesting item. */
function StashSprite({
  look,
  x,
  y,
  radius,
}: { look: StashLook } & Record<'x' | 'y' | 'radius', number>) {
  return (
    <g
      className="sprite sprite-stash"
      pointerEvents="none"
      transform={`translate(${x} ${y}) scale(${radius / (manifest.grid / 2)})`}
    >
      <ItemPicture {...look} />
    </g>
  );
}

/**
 * What the map draws for an entity: its sprite, scaled so the sprite's circle is the entity's
 * radius (never under `MIN_RADIUS`), or a disc when the prototype has no sprite. A transparent
 * disc under it keeps the whole circle clickable. The sprite itself takes no pointer events: its
 * `<use>`s are rebuilt at every animation frame, and a press on a node that goes before the release
 * is never a click (#393); the hit disc is the one stable target.
 */
export function EntitySprite({ stash, ...props }: EntitySpriteProps) {
  const { entity, x, y } = props;
  const radius = drawnRadius(entity);
  return (
    <>
      <circle className="sprite-hit" cx={x} cy={y} r={radius} fill="transparent" />
      {stash ? <StashSprite look={stash} {...{ x, y, radius }} /> : <OwnSprite {...props} />}
    </>
  );
}

/** The sprite of what the entity itself is. */
function OwnSprite({ entity, effect, x, y, wallTurn }: EntitySpriteProps) {
  const look = lookOf(entity, manifest, reportGap, wallTurn);
  const radius = drawnRadius(entity);
  return (
    <>
      {look.kind === 'disc' && <Disc x={x} y={y} radius={radius} color={look.color} />}
      {look.kind === 'remains' && (
        <RemainsSprite entity={entity} remains={look.remains} x={x} y={y} />
      )}
      {look.kind === 'stain' && <StainSprite stain={look.stain} x={x} y={y} />}
      {look.kind === 'sprite' && (
        <PlayingSprite entity={entity} look={look} effect={effect} x={x} y={y} />
      )}
    </>
  );
}

/** The entity's picture for the entity panel: the first idle frame (scenery: the one the map shows), still, `size` px square. */
export function SpriteIcon({ entity, size = 40 }: { entity: Resource; size?: number }) {
  const look = lookOf(entity, manifest, reportGap);
  return (
    <svg
      className="sprite-icon"
      viewBox="-16 -16 32 32"
      width={size}
      height={size}
      aria-hidden="true"
      data-icon={look.kind}
    >
      {look.kind === 'disc' && (
        <circle r={15} fill={look.color} stroke="#231d17" strokeWidth={1.5} />
      )}
      {look.kind === 'remains' && (
        <g className="sprite-remains" style={coloursStyle(look.remains.colours)}>
          <use href={`#${look.remains.frame}`} {...BOX} />
        </g>
      )}
      {look.kind === 'stain' && (
        <g style={coloursStyle(look.stain.colours)} opacity={look.stain.opacity}>
          <use href={`#${look.stain.frame}`} {...BOX} />
        </g>
      )}
      {look.kind === 'sprite' && <IconUses look={look} id={entity.id} />}
    </svg>
  );
}

function IconUses({ look, id }: { look: Extract<Look, { kind: 'sprite' }>; id: string }) {
  const { states } = manifest.categories[look.appearance.category]!;
  const frames = states.idle ?? states.static!;
  const frameNo = states.idle === undefined ? stillFrameIndex(frames, id) : 0;
  return (
    <g style={coloursStyle(look.appearance.colours)}>
      <Uses
        frame={frames.frames[frameNo]!}
        anchors={frames.anchors?.[frameNo]}
        appearance={look.appearance}
        sprites={manifest}
      />
    </g>
  );
}
