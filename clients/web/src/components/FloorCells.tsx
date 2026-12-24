import {
  memo,
  type CSSProperties,
  type KeyboardEvent,
  type MouseEvent,
  type SyntheticEvent,
} from 'react';
import type { Resource } from '../resources/cache.ts';
import { markState } from './markState.ts';
import { floorColorOf } from './materials.ts';
import { polygonOf, toSvg, type Cells } from './shapes.ts';

/** The cells drawn as the floor plan: the `floor` ones (`docs/resources.md` "Cells"). */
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

/** Memoised, with no handlers of its own: a level has over a thousand, and few change at a time. */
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
      <polygon className="floor-cell-fill" points={points} vectorEffect="non-scaling-stroke" />
      {outlined && (
        <polygon
          className="floor-cell-shape"
          points={points}
          fill="none"
          stroke="currentColor"
          strokeWidth={1}
          vectorEffect="non-scaling-stroke"
        />
      )}
      {selected && <SelectedRing points={points} />}
    </g>
  );
});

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
  /** The area's `floorColor`. */
  floorColor?: unknown;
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

/** The floor that has been seen, in the area's colour, or grey where it is only remembered; under the walls and entities. */
export function FloorCells(props: FloorCellsProps) {
  const { cells, floorColor, outlined, selectedId } = props;
  const style = { '--floor': floorColorOf(floorColor) } as CSSProperties;
  return (
    <g className="floor-cells" style={style} {...floorHandlers(props)}>
      {floorCellsOf(cells).map((cell) => (
        <FloorCell
          key={cell.id}
          cell={cell}
          selected={cell.id === selectedId}
          outlined={outlined}
        />
      ))}
    </g>
  );
}
