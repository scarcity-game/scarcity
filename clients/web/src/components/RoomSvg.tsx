import {
  memo,
  useEffect,
  useId,
  useRef,
  useState,
  type FocusEvent,
  type KeyboardEvent,
  type MouseEvent,
  type PointerEvent,
} from 'react';
import type { ShownWay } from '../game/control/useNavigation.ts';
import { isFixture } from '../inspector/childOrder.ts';
import { resourceName } from '../resources/resourceName.ts';
import { isRemembered, type Resource } from '../resources/cache.ts';
import { numberAt } from '../resources/timedEffects.ts';
import { drawnRadius, isAsleep, phaseOf } from '../sprites/choice.ts';
import { EntitySprite } from '../sprites/Sprite.tsx';
import { manifest } from '../sprites/manifest.ts';
import { wallTurnAt } from '../sprites/stain.ts';
import { stashLookOf, type StashLook } from '../sprites/stashLook.ts';
import { FloorCells, floorCellsOf } from './FloorCells.tsx';
import { RangeLegend, RangeRings, type ShownRanges } from './RangeRings.tsx';
import { HealthBars } from './HealthBars.tsx';
import { CommandButton } from '../keys/CommandButton.tsx';
import { PREFS } from '../prefs/catalogue.ts';
import { usePreference } from '../prefs/store.ts';
import { SleepMarks } from './SleepMarks.tsx';
import { markState } from './markState.ts';
import { materialLook, patternId, type MaterialPatterns } from './materials.ts';
import { boundsOfShapes, polygonOf, entityPoint, svgBoxOf, toSvg, type Cells } from './shapes.ts';
import { useMapView } from './useMapView.ts';
import { HUNG_HEIGHT, withRoomForTops } from './lean.ts';
import { LeanContext, useLeanStore } from './useLean.ts';
import { OnWall, WallDepth } from './WallDepth.tsx';
import { actionInProgressOf, field, pointOf, type Point } from '../resources/fields.ts';
import { WayOverlay } from './WayOverlay.tsx';

/**
 * Where an entity is moving to, while it moves: a `step` (or any `channel`
 * action) with a `params.to`. Null when it isn't moving.
 */
export function moveTarget(state: Resource): Point | null {
  const action = actionInProgressOf(state);
  if (action?.type !== 'step' && action?.timing !== 'channel') return null;
  return pointOf(field(action.params, 'to'));
}

const PAD = 0.5; // world units around the room inside the viewBox

function Ring({
  x,
  y,
  r,
  className,
  strokeWidth,
  dashed,
}: {
  x: number;
  y: number;
  r: number;
  className: string;
  strokeWidth: number;
  dashed?: boolean;
}) {
  return (
    <circle
      className={className}
      cx={x}
      cy={y}
      r={r}
      fill="none"
      stroke="currentColor"
      strokeWidth={strokeWidth}
      strokeDasharray={dashed ? '4 3' : undefined}
      vectorEffect="non-scaling-stroke"
    />
  );
}

interface RingFlags {
  highlighted: boolean;
  selected: boolean;
}

interface RingsProps extends RingFlags {
  x: number;
  y: number;
  r: number;
}

function Rings({ x, y, r, highlighted, selected }: RingsProps) {
  return (
    <>
      <Ring x={x} y={y} r={r + 0.6} className="focus-ring" strokeWidth={2} />
      {selected && <Ring x={x} y={y} r={r + 0.35} className="selected-ring" strokeWidth={2} />}
      {highlighted && (
        <Ring x={x} y={y} r={r + 0.25} className="highlight-ring" strokeWidth={3} dashed />
      )}
    </>
  );
}

/** What the room tells its owner: a mark is selected (null: the empty map), or hovered. */
export interface RoomEvents {
  onSelect?: (entityId: string | null) => void;
  /** The hovered or focused mark's id and element; null when it is left. */
  onHover?: (entityId: string | null, mark: SVGGElement | null) => void;
}

function isActivation(event: KeyboardEvent): boolean {
  return event.key === 'Enter' || event.key === ' ';
}

function markHandlers(id: string, { onSelect, onHover }: RoomEvents) {
  function select() {
    onSelect?.(id);
  }
  function enter(event: { currentTarget: SVGGElement }) {
    onHover?.(id, event.currentTarget);
  }
  function leave() {
    onHover?.(null, null);
  }
  return {
    onClick: (event: MouseEvent) => {
      event.stopPropagation();
      select();
    },
    onKeyDown: (event: KeyboardEvent) => {
      if (!isActivation(event)) return;
      event.preventDefault();
      select();
    },
    onPointerEnter: enter,
    onFocus: enter,
    onPointerLeave: leave,
    onBlur: leave,
  };
}

interface EntityMarkProps extends RingFlags, RoomEvents {
  entity: Resource;
  /** For a stash: what it shows of its items. */
  stashItem?: StashLook['item'];
  stashMore?: boolean;
  /** The type of the effect that acts upon it in the advance on screen. */
  effect?: string;
  /** For a stain on a wall: the screen angle of the wall's face. */
  wallTurn?: number;
}

/**
 * A mark: no label (#79); its name is its accessible name, and the entity panel shows the rest. Memoised, as are the
 * polygons: an area has hundreds and few change in a frame, so its props are the entity itself and plain values.
 */
const EntityMark = memo(function EntityMark(props: EntityMarkProps) {
  const { entity, stashItem, stashMore, highlighted, selected, effect, wallTurn } = props;
  const pos = entityPoint(entity);
  if (!pos) return null;
  const { x, y } = toSvg(pos);
  const stash = stashItem && { item: stashItem, more: stashMore === true };
  return (
    <g
      data-entity-id={entity.id}
      data-kind={String(entity.entityKind)}
      className={highlighted ? 'entity-mark highlighted' : 'entity-mark'}
      role="button"
      tabIndex={0}
      aria-label={isAsleep(entity) ? `${resourceName(entity)}, asleep` : resourceName(entity)}
      {...markState(entity, selected)}
      {...markHandlers(entity.id, props)}
    >
      <EntitySprite {...{ entity, stash, effect, x, y, wallTurn }} />
      <Rings {...{ x, y, r: drawnRadius(entity), highlighted, selected }} />
    </g>
  );
});

interface RoomSvgProps extends RoomEvents {
  entities: Resource[];
  /** Everything known of the area: where a stash's items are found. */
  resources?: ReadonlyMap<string, Resource>;
  /** The area's cells by id: a wall is drawn with its cell's polygon, the floor with the floor cells. */
  cells?: Cells;
  /** The area's `floor`: what it is made of. */
  floor?: unknown;
  /** The game's pattern per wall material (`Game.materialPatterns`); absent: the manifest's defaults. */
  materialPatterns?: MaterialPatterns;
  /** The entity a log entry under the pointer is about; drawn with a ring. */
  highlightId?: string | null;
  /**
   * The entity the view stays centred on (a spectator follows it), framed to its `vision` when it
   * has one; a manual pan calls `onStopFollow`.
   */
  followedId?: string | null;
  /** Changes each time following (re)starts: the view drops the user's zoom and frames afresh. */
  followFraming?: number;
  onStopFollow?: () => void;
  /** The selected entity; drawn with a ring. */
  selectedId?: string | null;
  /** Entities an effect of the advance on screen has as its target; their sprite shows being acted upon. */
  actedUpon?: ReadonlyMap<string, string>;
  /** The way of the user's entity, under the pointer or being walked. */
  way?: ShownWay | null;
  /** How far the selected creature sees and attacks. */
  ranges?: ShownRanges | undefined;
  /** The world point the pointer rests on; null once it moves on. */
  onRest?: (point: Point | null) => void;
  /** A right click at a world point; without it the browser's own menu shows. */
  onAct?: (point: Point) => void;
  /** The game time shown, which how far the followed entity sees depends on. */
  now?: number;
  /** The user's own entity: it gets no health bar on the map, and the arrow keys are its steps, not the map's. */
  ownId?: string;
}

function flagsOf(id: string, { highlightId, selectedId }: RoomSvgProps): RingFlags {
  return {
    highlighted: id === highlightId,
    selected: id === selectedId,
  };
}

/** The view's follow: the followed entity's drawn position, when it is in this room. */
function followOf({ followedId, followFraming, onStopFollow, entities, now }: RoomSvgProps) {
  const entity = followedId ? entities.find((candidate) => candidate.id === followedId) : undefined;
  const pos = entity && entityPoint(entity);
  if (!pos) return null;
  const radius = numberAt(entity, 'vision', now);
  const framing = `${followedId}:${followFraming ?? 0}`;
  return { point: toSvg(pos), radius, framing, stop: onStopFollow ?? (() => {}) };
}

/**
 * The area as an SVG in world units. The world's origin is bottom-left with y
 * up, SVG's is top-left with y down, so every y is drawn at `height - y`.
 * **A left click never acts:** on a mark it selects it, on the empty map it clears the selection. A right click acts.
 */
export function RoomSvg({ onRest, onAct, ...props }: RoomSvgProps) {
  const arrowsPan = props.ownId === undefined;
  const view = useMapView(roomBox(props), followOf(props), arrowsPan);
  const pointer = useMapPointer(view, { onSelect: props.onSelect, onRest, onAct });
  const scope = useId();
  const [cellsShown] = usePreference(PREFS.showFloorCells);
  const lean = useLeanStore(view.svgProps.ref, view.box);
  return (
    <>
      <svg
        className="room-svg"
        role="img"
        aria-label="Room"
        aria-keyshortcuts={arrowsPan ? 'ArrowLeft ArrowRight ArrowUp ArrowDown' : undefined}
        tabIndex={0}
        viewBox={view.viewBox}
        preserveAspectRatio="xMidYMid meet"
        {...view.svgProps}
        {...pointer}
      >
        <LeanContext.Provider value={lean}>
          <RoomLayers scope={scope} cellsShown={cellsShown} {...props} />
        </LeanContext.Provider>
      </svg>
      <MapControls view={view} />
      {props.ranges && <RangeLegend shown={props.ranges} />}
    </>
  );
}

type LayerProps = Omit<RoomSvgProps, 'onRest' | 'onAct'> & { scope: string; cellsShown: boolean };

/**
 * What the map draws, bottom to top: the floor (its cells outlined by the "Show floor cells" preference), walls (their
 * faces, what hangs on them, their tops), moves, the selected creature's ranges, the way, the other marks, health
 * bars, who sleeps. A pan or zoom draws none of them anew, nor does the way.
 */
function RoomLayers({ way, ranges, ...props }: LayerProps) {
  return (
    <>
      <Ground {...props} />
      {ranges && <RangeRings shown={ranges} entities={props.entities} />}
      {way && <WayOverlay shown={way} />}
      <Marks {...props} />
    </>
  );
}

const Ground = memo(function Ground(props: LayerProps) {
  return (
    <>
      <PatternDefs {...props} />
      <FloorCells
        cells={props.cells}
        floor={props.floor}
        scope={props.scope}
        outlined={props.cellsShown}
        selectedId={props.selectedId}
        onSelect={props.onSelect}
        onHover={props.onHover}
      />
      <Walls {...props} />
      <MoveArrows entities={props.entities} />
    </>
  );
});

/** The walls as drawn, with what hangs on them under their tops, and above their footprints, which select them. */
function Walls(props: LayerProps) {
  const [focusedId, setFocusedId] = useState<string | null>(null);
  function onFocus({ target }: FocusEvent<SVGGElement>) {
    // Not after a click, as CSS `:focus-visible` has it.
    setFocusedId(target.matches(':focus-visible') ? (target.dataset.entityId ?? null) : null);
  }
  return (
    <>
      <WallDepth {...props} focusedId={focusedId}>
        <g className="wall-footprints" onFocus={onFocus} onBlur={() => setFocusedId(null)}>
          <PolygonMarks {...props} />
        </g>
        <HungMarks {...props} />
      </WallDepth>
    </>
  );
}

const Marks = memo(function Marks(props: LayerProps) {
  return (
    <>
      <RoomMarks {...props} />
      <HealthBars entities={props.entities} ownId={props.ownId} />
      <SleepMarks entities={props.entities} />
    </>
  );
});

/** How long the pointer stays on a point before it rests there (wall ms). */
export const REST_MS = 150;

/** Tells where the pointer rests, once, and that it has moved on. */
function useRestingPointer(onRest: RoomSvgProps['onRest']) {
  const timer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);
  const told = useRef(false);
  useEffect(() => () => clearTimeout(timer.current), []);
  return (point: Point | null) => {
    clearTimeout(timer.current);
    if (told.current) onRest?.(null);
    told.current = false;
    if (point === null || !onRest) return;
    timer.current = setTimeout(() => {
      told.current = true;
      onRest(point);
    }, REST_MS);
  };
}

type PointerEvents = Pick<RoomSvgProps, 'onSelect' | 'onRest' | 'onAct'>;

/**
 * The map's own clicks and pointer moves, composed with the view's drag handlers: a click on the empty map clears the
 * selection, a right click acts on the world point under it.
 */
function useMapPointer(view: ReturnType<typeof useMapView>, events: PointerEvents) {
  const { onSelect, onAct, onRest } = events;
  const moveTo = useRestingPointer(onRest);
  function worldAt(event: { clientX: number; clientY: number }) {
    return toSvg(view.unitAt({ x: event.clientX, y: event.clientY }));
  }
  return {
    onClick: () => onSelect?.(null),
    onContextMenu: (event: MouseEvent) => {
      if (!onAct) return;
      event.preventDefault();
      onAct(worldAt(event));
    },
    onPointerMove: (event: PointerEvent<SVGSVGElement>) => {
      view.svgProps.onPointerMove(event);
      moveTo(worldAt(event));
    },
    onPointerLeave: () => moveTo(null),
  };
}

/** The view that fits the loaded shapes and the walls' tops (a room with none shows a unit square). */
function roomBox({ entities, cells }: RoomSvgProps) {
  const bounds = boundsOfShapes([...entities, ...floorCellsOf(cells)], cells) ?? {
    minX: 0,
    minY: 0,
    maxX: 1,
    maxY: 1,
  };
  const box = svgBoxOf(bounds, PAD);
  const walled = entities.some((entity) => polygonOf(entity, cells));
  return walled ? withRoomForTops(box, PAD) : box;
}

/**
 * One SVG `<pattern>` per wall pattern in use, in world units: a tile is `metres` wide and the
 * pattern's origin is the world's, so the texture scales with the zoom and lines up across
 * walls. The flat `fallbackColor` is under the symbol, which is inlined by `SpriteSheets`.
 */
function PatternDefs({ scope, ...props }: RoomSvgProps & { scope: string }) {
  const names = patternNamesOf(props);
  if (names.length === 0) return null;
  return (
    <defs>
      {names.map((name) => (
        <PatternTile key={name} name={name} scope={scope} />
      ))}
    </defs>
  );
}

function patternNamesOf({ entities, cells, materialPatterns }: RoomSvgProps): string[] {
  const names = new Set<string>();
  for (const entity of entities) {
    const name =
      polygonOf(entity, cells) && materialLook(entity.material, materialPatterns).pattern;
    if (name) names.add(name);
  }
  return [...names];
}

function PatternTile({ name, scope }: { name: string; scope: string }) {
  const { metres, fallbackColor } = manifest.patterns[name]!;
  return (
    <pattern
      id={patternId(scope, name)}
      patternUnits="userSpaceOnUse"
      width={metres}
      height={metres}
    >
      <rect width={metres} height={metres} fill={fallbackColor} />
      <use href={`#pattern.${name}`} width={metres} height={metres} />
    </pattern>
  );
}

/**
 * The footprints of the entities with a polygon: unpainted, and what selects them. Below the circle entities. Keyed on
 * the shape, never on a kind.
 */
function PolygonMarks(props: RoomSvgProps) {
  const { entities, cells, onSelect, onHover } = props;
  return entities.map((entity) => {
    const polygon = polygonOf(entity, cells);
    if (!polygon) return null;
    return (
      <PolygonMark
        key={entity.id}
        entity={entity}
        points={pointsText(polygon)}
        {...flagsOf(entity.id, props)}
        {...{ onSelect, onHover }}
      />
    );
  });
}

function pointsText(polygon: readonly Point[]): string {
  return polygon
    .map((point) => toSvg(point))
    .map(({ x, y }) => `${x},${y}`)
    .join(' ');
}

interface PolygonMarkProps extends RingFlags, RoomEvents {
  entity: Resource;
  points: string;
}

const PolygonMark = memo(function PolygonMark(props: PolygonMarkProps) {
  const { entity, points, highlighted, selected } = props;
  return (
    <g
      data-entity-id={entity.id}
      data-kind={String(entity.entityKind)}
      data-shape="polygon"
      className={highlighted ? 'entity-mark highlighted' : 'entity-mark'}
      role="button"
      tabIndex={0}
      aria-label={resourceName(entity)}
      {...markState(entity, selected)}
      {...markHandlers(entity.id, props)}
    >
      <polygon className="polygon-shape" points={points} fill="transparent" />
    </g>
  );
});

/**
 * Entities others may stand on or over (`overlap`: a corpse, a stain, stairs) first, so the marks of those
 * standing there are drawn over them; otherwise in the given order. Lowest is what covers the ground (lichen, a
 * puddle): blood falls on it. Then stains, the oldest stage lowest (fresh blood lies on old stains), and within
 * a stage in an order their ids pick. Stairs, stashes and corpses go over blood, or it would hide them.
 */
export function underFirst(entities: readonly Resource[]): Resource[] {
  const stages = Object.keys(manifest.stains.stages);
  function stageOf(entity: Resource) {
    return typeof entity.prototype === 'string' ? stages.indexOf(entity.prototype) : -1;
  }
  const stains = entities
    .filter((entity) => stageOf(entity) >= 0)
    .sort(
      (first, second) =>
        stageOf(second) - stageOf(first) ||
        phaseOf(first.id, 0x7fffffff) - phaseOf(second.id, 0x7fffffff),
    );
  const rest = entities.filter((entity) => stageOf(entity) < 0);
  const flat = rest.filter((entity) => entity.overlap === true);
  return [
    ...flat.filter((entity) => isFixture(entity)),
    ...stains,
    ...flat.filter((entity) => !isFixture(entity)),
    ...rest.filter((entity) => entity.overlap !== true),
  ];
}

/** For a stain `on` a wall: the screen angle of the wall's face nearest it, to draw it along. */
function wallTurnOf(
  entity: Resource,
  pos: Point,
  byId: ReadonlyMap<string, Resource>,
  cells?: Cells,
): number | undefined {
  const wall = typeof entity.on === 'string' ? byId.get(entity.on) : undefined;
  const polygon = wall === undefined ? null : polygonOf(wall, cells);
  return polygon ? wallTurnAt(pos, polygon) : undefined;
}

/** What hangs on a wall: it is drawn with the walls, under their tops. */
function isHung(entity: Resource): boolean {
  return entity.mounted === true;
}

/** How high up its wall a mark is (a stain on one lies on the top), or null if it is on none. */
function heightOn(entity: Resource, wallTurn: number | undefined): number | null {
  if (isHung(entity)) return HUNG_HEIGHT;
  return wallTurn === undefined ? null : 1;
}

function HungMarks(props: RoomSvgProps) {
  const byId = new Map(props.entities.map((entity) => [entity.id, entity]));
  return props.entities
    .filter((entity) => isHung(entity))
    .map((entity) => markOf(entity, byId, props));
}

function RoomMarks(props: RoomSvgProps) {
  const byId = new Map(props.entities.map((entity) => [entity.id, entity]));
  return underFirst(props.entities.filter((entity) => !isHung(entity))).map((entity) =>
    markOf(entity, byId, props),
  );
}

function markOf(entity: Resource, byId: ReadonlyMap<string, Resource>, props: RoomSvgProps) {
  const { resources, cells, actedUpon, onSelect, onHover } = props;
  const pos = entityPoint(entity);
  // A wall is its cell's polygon: never a disc, even while its cell is not loaded.
  if (!pos || polygonOf(entity, cells) || typeof entity.cell === 'string') return null;
  const stash = stashLookOf(entity, resources);
  const wallTurn = wallTurnOf(entity, pos, byId, cells);
  const mark = (
    <EntityMark
      key={entity.id}
      entity={entity}
      stashItem={stash?.item}
      stashMore={stash?.more}
      effect={actedUpon?.get(entity.id)}
      wallTurn={wallTurn}
      {...flagsOf(entity.id, props)}
      {...{ onSelect, onHover }}
    />
  );
  const height = heightOn(entity, wallTurn);
  if (height === null) return mark;
  return (
    <OnWall key={entity.id} at={toSvg(pos)} height={height}>
      {mark}
    </OnWall>
  );
}

/**
 * An arrow from each moving entity to where it is going, under the marks, so
 * a move in progress shows while other things happen. It shrinks as the
 * entity gets there and is gone when the move ends.
 */
function MoveArrows({ entities }: { entities: Resource[] }) {
  const markerId = useId();
  const arrows = entities.flatMap((entity) => {
    const from = entityPoint(entity);
    // A remembered entity's action is as old as the rest of it.
    const to = isRemembered(entity) ? null : moveTarget(entity);
    if (!from || !to || (from.x === to.x && from.y === to.y)) return [];
    return [{ id: entity.id, a: toSvg(from), b: toSvg(to) }];
  });
  if (arrows.length === 0) return null;
  return (
    <g className="move-arrows" aria-hidden="true">
      <ArrowHead id={markerId} />
      {arrows.map(({ id, a, b }) => (
        <MoveArrow key={id} id={id} a={a} b={b} markerId={markerId} />
      ))}
    </g>
  );
}

function ArrowHead({ id }: { id: string }) {
  return (
    <defs>
      <marker
        id={id}
        viewBox="0 0 10 10"
        refX="9"
        refY="5"
        markerWidth="6"
        markerHeight="6"
        orient="auto-start-reverse"
      >
        <path d="M 0 0 L 10 5 L 0 10 z" fill="currentColor" />
      </marker>
    </defs>
  );
}

function MoveArrow({ id, a, b, markerId }: { id: string; a: Point; b: Point; markerId: string }) {
  return (
    <line
      className="move-arrow"
      data-entity={id}
      x1={a.x}
      y1={a.y}
      x2={b.x}
      y2={b.y}
      stroke="currentColor"
      strokeWidth={1.5}
      strokeDasharray="4 3"
      vectorEffect="non-scaling-stroke"
      markerEnd={`url(#${markerId})`}
    />
  );
}

function MapControls({ view }: { view: ReturnType<typeof useMapView> }) {
  return (
    <div className="map-controls" role="group" aria-label="Map view">
      <CommandButton command="zoom-in" onAct={view.zoomIn} />
      <CommandButton command="zoom-out" onAct={view.zoomOut} />
      <CommandButton command="fit" onAct={view.isFitted ? null : view.fit} />
    </div>
  );
}
