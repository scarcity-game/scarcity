import { useId, type KeyboardEvent, type MouseEvent, type PointerEvent } from 'react';
import type { NavigationOverlay } from '../game/control/useNavigation.ts';
import { nameOf } from '../inspector/facts.ts';
import { isRemembered, type Resource } from '../resources/cache.ts';
import { numberAt } from '../resources/timedEffects.ts';
import { drawnRadius, isAsleep, phaseOf } from '../sprites/choice.ts';
import { EntitySprite } from '../sprites/Sprite.tsx';
import { manifest } from '../sprites/manifest.ts';
import { wallTurnAt } from '../sprites/stain.ts';
import { stashLookOf, type StashLook } from '../sprites/stashLook.ts';
import { FloorCells, floorCellsOf } from './FloorCells.tsx';
import { HealthBars } from './HealthBars.tsx';
import { PREFS } from '../prefs/catalogue.ts';
import { usePreference } from '../prefs/store.ts';
import { SleepMarks } from './SleepMarks.tsx';
import { markState } from './markState.ts';
import { fillOf, lookOf, patternId, type MaterialPatterns } from './materials.ts';
import {
  boundsOfShapes,
  polygonOf,
  positionOf as pointOf,
  svgBoxOf,
  toSvg,
  type Cells,
  type Point,
} from './shapes.ts';
import { useMapView } from './useMapView.ts';
import { field, numberField } from '../resources/fields.ts';
import { WayOverlay } from './WayOverlay.tsx';

/**
 * Where an entity is moving to, while it moves: a `step` (or any `channel`
 * action) with a `params.to`. Null when it isn't moving.
 */
export function moveTarget(state: Resource): Point | null {
  const action = state.actionInProgress;
  if (field(action, 'type') !== 'step' && field(action, 'timing') !== 'channel') return null;
  const to = field(field(action, 'params'), 'to');
  const x = numberField(to, 'x');
  const y = numberField(to, 'y');
  return x !== undefined && y !== undefined ? { x, y } : null;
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

function Rings({ x, y, r, flags }: { x: number; y: number; r: number; flags: RingFlags }) {
  const { highlighted, selected } = flags;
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
      if (!onSelect) return; // not selectable (Navigate is on): the click is the map's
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

interface EntityMarkProps {
  entity: Resource;
  /** For a stash: what it shows of its items. */
  stash?: StashLook;
  pos: Point;
  flags: RingFlags;
  events: RoomEvents;
  actedUpon?: ReadonlyMap<string, string>;
  /** For a stain on a wall: the screen angle of the wall's face. */
  wallTurn?: number;
}

/** A mark: no label (#79); its name is its accessible name, and the entity panel shows the rest. */
function EntityMark(props: EntityMarkProps) {
  const { entity, stash, pos, flags, events, actedUpon, wallTurn } = props;
  const { x, y } = toSvg(pos);
  return (
    <g
      data-entity-id={entity.id}
      data-kind={String(entity.entityKind)}
      className={flags.highlighted ? 'entity-mark highlighted' : 'entity-mark'}
      role="button"
      tabIndex={0}
      aria-label={isAsleep(entity) ? `${nameOf(entity)}, asleep` : nameOf(entity)}
      {...markState(entity, flags.selected)}
      {...markHandlers(entity.id, events)}
    >
      <EntitySprite {...{ entity, stash, actedUpon, x, y, wallTurn }} />
      <Rings x={x} y={y} r={drawnRadius(entity)} flags={flags} />
    </g>
  );
}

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
  /**
   * Navigate is on: the way is drawn, and a click on the map goes there instead of clearing the
   * selection.
   */
  navigation?: NavigationOverlay | null;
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
  const pos = entity && pointOf(entity);
  if (!pos) return null;
  const radius = numberAt(entity, 'vision', now);
  const framing = `${followedId}:${followFraming ?? 0}`;
  return { point: toSvg(pos), radius, framing, stop: onStopFollow ?? (() => {}) };
}

/**
 * The area as an SVG in world units. The world's origin is bottom-left with y
 * up, SVG's is top-left with y down, so every y is drawn at `height - y`.
 * A click on a mark selects it; a click on the empty map clears the selection. While Navigate is on no
 * mark is selectable or hoverable and any click, on a mark too, goes there.
 */
export function RoomSvg(props: RoomSvgProps) {
  const { navigation, ownId } = props;
  const arrowsPan = ownId === undefined;
  const view = useMapView(roomBox(props), followOf(props), arrowsPan);
  const pointer = mapPointer(view, props);
  const scope = useId();
  const [cellsShown] = usePreference(PREFS.showFloorCells);
  return (
    <>
      <svg
        className={navigation ? 'room-svg navigating' : 'room-svg'}
        role="img"
        aria-label="Room"
        aria-keyshortcuts={arrowsPan ? 'ArrowLeft ArrowRight ArrowUp ArrowDown + - 0' : '+ - 0'}
        tabIndex={0}
        viewBox={view.viewBox}
        preserveAspectRatio="xMidYMid meet"
        {...view.svgProps}
        {...pointer}
      >
        <RoomLayers scope={scope} cellsShown={cellsShown} {...props} />
      </svg>
      <MapControls view={view} />
    </>
  );
}

/** What the map draws, bottom to top: the floor (its cells outlined by the "Show floor cells" preference), walls, moves, the way of Navigate, marks, health bars, who sleeps. */
function RoomLayers(allProps: RoomSvgProps & { scope: string; cellsShown: boolean }) {
  const { cellsShown, navigation } = allProps;
  // With Navigate on nothing on the map is selectable or hoverable: a click anywhere is a place to go.
  const props = navigation ? { ...allProps, onSelect: undefined, onHover: undefined } : allProps;
  return (
    <>
      <PatternDefs {...props} />
      <FloorCells
        cells={props.cells}
        floor={props.floor}
        scope={props.scope}
        outlined={cellsShown}
        selectedId={props.selectedId}
        onSelect={props.onSelect}
        onHover={props.onHover}
      />
      <PolygonMarks {...props} />
      <MoveArrows entities={props.entities} />
      {navigation && <WayOverlay overlay={navigation} />}
      <RoomMarks {...props} />
      <HealthBars entities={props.entities} ownId={props.ownId} />
      <SleepMarks entities={props.entities} />
    </>
  );
}

/**
 * The map's own clicks and pointer moves: a click on the empty map clears the selection, or with
 * Navigate on goes to the world point under it; then the pointer is reported too, for the
 * preview. Composed with the view's drag handlers.
 */
function mapPointer(view: ReturnType<typeof useMapView>, { navigation, onSelect }: RoomSvgProps) {
  function worldAt(event: { clientX: number; clientY: number }) {
    return toSvg(view.unitAt({ x: event.clientX, y: event.clientY }));
  }
  return {
    onClick: (event: MouseEvent) =>
      navigation ? navigation.onGo(worldAt(event)) : onSelect?.(null),
    onPointerMove: (event: PointerEvent<SVGSVGElement>) => {
      view.svgProps.onPointerMove(event);
      navigation?.onHover(worldAt(event));
    },
    onPointerLeave: () => navigation?.onHover(null),
  };
}

/** The view that fits the loaded shapes (a room with none shows a unit square). */
function roomBox({ entities, cells }: RoomSvgProps) {
  const bounds = boundsOfShapes([...entities, ...floorCellsOf(cells)], cells) ?? {
    minX: 0,
    minY: 0,
    maxX: 1,
    maxY: 1,
  };
  return svgBoxOf(bounds, PAD);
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
    const name = polygonOf(entity, cells) && lookOf(entity.material, materialPatterns).pattern;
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

/** Entities with a polygon, drawn first so the circle entities are above them. Keyed on the shape, never on a kind. */
function PolygonMarks(props: RoomSvgProps & { scope: string }) {
  const { entities, cells, onSelect, onHover, scope } = props;
  const events: RoomEvents = { onSelect, onHover };
  return entities.map((entity) => {
    const polygon = polygonOf(entity, cells);
    if (!polygon) return null;
    const flags = flagsOf(entity.id, props);
    return (
      <PolygonMark
        key={entity.id}
        entity={entity}
        polygon={polygon}
        fill={fillOf(lookOf(entity.material, props.materialPatterns), scope)}
        flags={flags}
        events={events}
      />
    );
  });
}

interface PolygonMarkProps {
  entity: Resource;
  polygon: Point[];
  fill: string;
  flags: RingFlags;
  events: RoomEvents;
}

function PolygonOutline({ points, flags }: { points: string; flags: RingFlags }) {
  return (
    <>
      <polygon
        className="focus-ring"
        points={points}
        fill="none"
        stroke="currentColor"
        strokeWidth={2}
        vectorEffect="non-scaling-stroke"
      />
      {(flags.selected || flags.highlighted) && <PolygonRing points={points} flags={flags} />}
    </>
  );
}

function PolygonRing({ points, flags }: { points: string; flags: RingFlags }) {
  return (
    <polygon
      className={flags.selected ? 'selected-ring' : 'highlight-ring'}
      points={points}
      fill="none"
      stroke="currentColor"
      strokeWidth={3}
      strokeDasharray={flags.selected ? undefined : '4 3'}
      vectorEffect="non-scaling-stroke"
    />
  );
}

function PolygonMark({ entity, polygon, fill, flags, events }: PolygonMarkProps) {
  const points = polygon
    .map((point) => toSvg(point))
    .map(({ x, y }) => `${x},${y}`)
    .join(' ');
  return (
    <g
      data-entity-id={entity.id}
      data-kind={String(entity.entityKind)}
      data-shape="polygon"
      className={flags.highlighted ? 'entity-mark highlighted' : 'entity-mark'}
      role="button"
      tabIndex={0}
      aria-label={nameOf(entity)}
      {...markState(entity, flags.selected)}
      {...markHandlers(entity.id, events)}
    >
      <polygon
        className="polygon-shape"
        points={points}
        fill={fill}
        stroke="#2b2d31"
        strokeWidth={1}
        vectorEffect="non-scaling-stroke"
      />
      <PolygonOutline points={points} flags={flags} />
    </g>
  );
}

/**
 * Entities others may stand on or over (`overlap`: a corpse, a stain, stairs) first, so the marks of those
 * standing there are drawn over them; otherwise in the given order. Stains go under everything else, the
 * oldest stage lowest (fresh blood lies on old stains), and within a stage in an order their ids pick.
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
  return [
    ...stains,
    ...rest.filter((entity) => entity.overlap === true),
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

function RoomMarks(props: RoomSvgProps) {
  const { entities, resources, cells, actedUpon, onSelect, onHover } = props;
  const events: RoomEvents = { onSelect, onHover };
  const byId = new Map(entities.map((entity) => [entity.id, entity]));
  return underFirst(entities).map((entity) => {
    const pos = pointOf(entity);
    // A wall is its cell's polygon: never a disc, even while its cell is not loaded.
    if (!pos || polygonOf(entity, cells) || typeof entity.cell === 'string') return null;
    return (
      <EntityMark
        key={entity.id}
        entity={entity}
        stash={stashLookOf(entity, resources)}
        pos={pos}
        flags={flagsOf(entity.id, props)}
        actedUpon={actedUpon}
        events={events}
        wallTurn={wallTurnOf(entity, pos, byId, cells)}
      />
    );
  });
}

/**
 * An arrow from each moving entity to where it is going, under the marks, so
 * a move in progress shows while other things happen. It shrinks as the
 * entity gets there and is gone when the move ends.
 */
function MoveArrows({ entities }: { entities: Resource[] }) {
  const markerId = useId();
  const arrows = entities.flatMap((entity) => {
    const from = pointOf(entity);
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
      <button type="button" aria-label="Zoom in" onClick={view.zoomIn}>
        +
      </button>
      <button type="button" aria-label="Zoom out" onClick={view.zoomOut}>
        −
      </button>
      <button type="button" onClick={view.fit} disabled={view.isFitted}>
        Fit
      </button>
    </div>
  );
}
