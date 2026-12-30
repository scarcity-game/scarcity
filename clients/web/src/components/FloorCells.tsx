import {
  memo,
  useMemo,
  type CSSProperties,
  type KeyboardEvent,
  type MouseEvent,
  type SyntheticEvent,
} from 'react';
import { isRemembered, type Resource } from '../resources/cache.ts';
import { markState } from './markState.ts';
import { manifest } from '../sprites/manifest.ts';
import { floorPatternOf, patternId } from './materials.ts';
import { polygonOf, toSvg, type Cells } from './shapes.ts';

/** The cells drawn as the floor plan: the `floor` ones (`docs/areas.md` "Cells"). */
export function floorCellsOf(cells: Cells | undefined): Resource[] {
  return [...(cells?.values() ?? [])].filter((cell) => cell.kind === 'floor');
}

function pointsText(cell: Resource): string | null {
  const polygon = polygonOf(cell);
  if (!polygon) return null;
  return polygon
    .map((point) => toSvg(point))
    .map(({ x, y }) => `${x},${y}`)
    .join(' ');
}

interface FloorCellProps {
  cell: Resource;
  selected: boolean;
  /** Outlined, and a button that picks the cell (the "Show floor cells" preference). */
  outlined: boolean;
}

const BUTTON = { role: 'button', tabIndex: 0, 'aria-label': 'floor cell' };

/** What is pointed at, see-through; `FloorFill` paints it. Memoised, with no handlers of its own: an area has over a thousand, and few change at a time. */
const FloorCell = memo(function FloorCell({ cell, selected, outlined }: FloorCellProps) {
  const points = pointsText(cell);
  if (!points) return null;
  const { 'aria-pressed': pressed, ...state } = markState(cell, selected);
  const button = outlined ? { ...BUTTON, 'aria-pressed': pressed } : {};
  return (
    <g
      data-cell-id={cell.id}
      className={outlined ? 'floor-cell outlined' : 'floor-cell'}
      {...button}
      {...state}
    >
      <polygon points={points} fill="transparent" />
      {outlined && <Outline points={points} />}
      {selected && <SelectedRing points={points} />}
    </g>
  );
});

function Outline({ points }: { points: string }) {
  return (
    <polygon
      className="floor-cell-shape"
      points={points}
      fill="none"
      stroke="currentColor"
      strokeWidth={1}
      vectorEffect="non-scaling-stroke"
    />
  );
}

function SelectedRing({ points }: { points: string }) {
  return (
    <polygon
      className="selected-ring"
      points={points}
      fill="none"
      stroke="currentColor"
      strokeWidth={3}
      vectorEffect="non-scaling-stroke"
    />
  );
}

interface FloorCellsProps {
  cells?: Cells;
  /** The area's `floor`: what it is made of. */
  floor?: unknown;
  /** Keeps pattern ids unique in the page. */
  scope: string;
  outlined: boolean;
  selectedId?: string | null;
  onSelect?: (id: string | null) => void;
  onHover?: (id: string | null, mark: SVGGElement | null) => void;
}

function cellAt(event: SyntheticEvent): SVGGElement | null {
  return (event.target as Element).closest<SVGGElement>('[data-cell-id]');
}

/** The handlers of all the cells, on their group. A click on a cell that isn't outlined is the map's. */
function floorHandlers({ outlined, onSelect, onHover }: FloorCellsProps) {
  function hover(event: SyntheticEvent) {
    const cell = cellAt(event);
    onHover?.(cell?.dataset.cellId ?? null, cell);
  }
  function select(event: SyntheticEvent): boolean {
    const id = cellAt(event)?.dataset.cellId;
    if (!outlined || !onSelect || !id) return false;
    onSelect(id);
    return true;
  }
  return {
    onPointerOver: hover,
    onFocus: hover,
    onPointerLeave: () => onHover?.(null, null),
    onBlur: () => onHover?.(null, null),
    onClick: (event: MouseEvent) => {
      if (select(event)) event.stopPropagation();
    },
    onKeyDown: (event: KeyboardEvent) => {
      if ((event.key === 'Enter' || event.key === ' ') && select(event)) event.preventDefault();
    },
  };
}

/** The slots of a floor pattern in greys: floor that is only remembered. */
const GREYS = {
  '--sprite-body': '#7d7d7d',
  '--sprite-detail': '#6e6e6e',
  '--sprite-accent': '#8e8e8e',
  '--sprite-outline': '#505050',
} as CSSProperties;

/**
 * The floor's texture mixed into the page's background, so that it stays quiet in either theme. The mix is in the tile:
 * see-through cells would show the seams where they overlap.
 */
function FloorTile({
  id,
  pattern,
  remembered,
}: {
  id: string;
  pattern: string;
  remembered: boolean;
}) {
  const { metres } = manifest.patterns[pattern]!;
  return (
    <pattern id={id} patternUnits="userSpaceOnUse" width={metres} height={metres}>
      <rect width={metres} height={metres} style={{ fill: 'var(--paper)' }} />
      <use
        href={`#pattern.${pattern}`}
        width={metres}
        height={metres}
        opacity={remembered ? 0.3 : 0.6}
        style={remembered ? GREYS : undefined}
      />
    </pattern>
  );
}

/**
 * The floor of `cells` in one shape. The browser paints a textured fill afresh for each shape that has it, so a shape
 * for each cell makes a pan stutter (`perf/README.md`). The line round each cell hides the seams.
 */
const FloorFill = memo(function FloorFill({ outline, fill }: { outline: string; fill: string }) {
  return (
    <path
      className="floor-fill"
      pointerEvents="none"
      d={outline}
      fill={fill}
      stroke={fill}
      strokeWidth={1}
      vectorEffect="non-scaling-stroke"
    />
  );
});

/** The cells' polygons as one path. */
function pathOf(cells: readonly Resource[]): string {
  return cells
    .map((cell) => pointsText(cell))
    .filter((points) => points !== null)
    .map((points) => `M${points}z`)
    .join('');
}

/** The floor cells, and the shapes of those in sight and of those only remembered. */
function useFloor(cells: Cells | undefined) {
  return useMemo(() => {
    const floorCells = floorCellsOf(cells);
    return {
      floorCells,
      seen: pathOf(floorCells.filter((cell) => !isRemembered(cell))),
      remembered: pathOf(floorCells.filter((cell) => isRemembered(cell))),
    };
  }, [cells]);
}

/** The floor that has been seen, in the area's texture, grey where it is only remembered; under the walls and entities. */
export function FloorCells(props: FloorCellsProps) {
  const { cells, floor, scope, outlined, selectedId } = props;
  const { floorCells, seen, remembered } = useFloor(cells);
  if (floorCells.length === 0) return null;
  const pattern = floorPatternOf(floor);
  const tile = patternId(scope, pattern);
  const greyTile = `${tile}-remembered`;
  return (
    <g className="floor-cells" {...floorHandlers(props)}>
      <defs>
        <FloorTile id={tile} pattern={pattern} remembered={false} />
        <FloorTile id={greyTile} pattern={pattern} remembered />
      </defs>
      <FloorFill outline={remembered} fill={`url(#${greyTile})`} />
      <FloorFill outline={seen} fill={`url(#${tile})`} />
      {floorCells.map((cell) => (
        <FloorCell key={cell.id} {...{ cell, outlined }} selected={cell.id === selectedId} />
      ))}
    </g>
  );
}
