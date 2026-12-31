// What a wall looks like (docs/decisions.md, "Walls lean from the middle of the view"): faces, then what hangs on them,
// then tops, drawn over the footprints' plan. Faces and tops take no pointer: the footprint is what is selected, the
// floor stays clickable.
import { useCallback, useMemo, useRef, type ReactNode } from 'react';
import { isRemembered, type Resource } from '../resources/cache.ts';
import { facePath, outerEdges, type LeanView, type WallEdge } from './lean.ts';
import { fillOf, materialLook, type MaterialPatterns } from './materials.ts';
import { cellOf, polygonOf, toSvg, type Cells } from './shapes.ts';
import { useLeaning } from './useLean.ts';
import type { Point } from '../resources/fields.ts';

/** The tops of one look, as one shape: the browser paints a textured fill afresh for each shape that has it. */
interface Tops {
  key: string;
  fill: string;
  grey: boolean;
  d: string;
}

/** The outer edges whose faces have one colour. */
interface Faces {
  key: string;
  fill: string;
  grey: boolean;
  edges: WallEdge[];
}

interface Layer {
  faces: Faces[];
  tops: Tops[];
  /** Each wall's outline, for its rings. */
  outlines: ReadonlyMap<string, string>;
}

interface Wall {
  entity: Resource;
  points: Point[];
}

/** How light a face is, in percent of its material's colour, by the way it looks: down the screen, sideways, up. */
function shadeOf({ ny }: WallEdge): number {
  if (ny > 0.7) return 50;
  return ny < -0.7 ? 30 : 40;
}

function faceFill(color: string, shade: number, grey: boolean): string {
  const dark = `color-mix(in srgb, ${color} ${shade}%, #000)`;
  return grey ? `color-mix(in srgb, ${dark} 50%, var(--paper))` : dark;
}

/** What is only remembered first: what is in sight goes over it. */
function greyFirst<T extends { grey: boolean }>(groups: Map<string, T>): T[] {
  return [...groups.values()].sort((first, second) => Number(second.grey) - Number(first.grey));
}

function groupOf<T>(groups: Map<string, T>, key: string, make: () => T): T {
  const found = groups.get(key) ?? make();
  groups.set(key, found);
  return found;
}

function facesOf(walls: readonly Wall[], materialPatterns?: MaterialPatterns): Faces[] {
  const groups = new Map<string, Faces>();
  for (const [i, edges] of outerEdges(walls.map((wall) => wall.points)).entries()) {
    const { entity } = walls[i]!;
    const { color } = materialLook(entity.material, materialPatterns);
    const grey = isRemembered(entity);
    for (const edge of edges) {
      const shade = shadeOf(edge);
      const key = `${color} ${shade} ${grey}`;
      const fill = faceFill(color, shade, grey);
      groupOf(groups, key, () => ({ key, fill, grey, edges: [] })).edges.push(edge);
    }
  }
  return greyFirst(groups);
}

function topsOf(
  walls: readonly Wall[],
  outlines: ReadonlyMap<string, string>,
  scope: string,
  materialPatterns?: MaterialPatterns,
): Tops[] {
  const groups = new Map<string, Tops>();
  for (const { entity } of walls) {
    const fill = fillOf(materialLook(entity.material, materialPatterns), scope);
    const grey = isRemembered(entity);
    const key = `${fill} ${grey}`;
    groupOf(groups, key, () => ({ key, fill, grey, d: '' })).d += `M${outlines.get(entity.id)}z`;
  }
  return greyFirst(groups);
}

/** `parts`: each wall followed by what has its polygon (its cell, else itself). */
function layerOf(
  parts: readonly Resource[],
  scope: string,
  materialPatterns?: MaterialPatterns,
): Layer {
  const walls = parts.flatMap((entity, i) => {
    const points = i % 2 === 0 ? polygonOf(parts[i + 1]!) : null;
    return points ? [{ entity, points: points.map(toSvg) }] : [];
  });
  const outlines = new Map(
    walls.map(({ entity, points }) => [entity.id, points.map(({ x, y }) => `${x},${y}`).join(' ')]),
  );
  return {
    faces: facesOf(walls, materialPatterns),
    tops: topsOf(walls, outlines, scope, materialPatterns),
    outlines,
  };
}

/** The same array for as long as it holds the same things. */
function useSameItems<T>(items: T[]): T[] {
  const same = useRef(items);
  if (same.current.length !== items.length || same.current.some((item, i) => item !== items[i]))
    same.current = items;
  return same.current;
}

/** The walls' layer, worked out once for each change of the walls: not for a frame, a pan or a zoom. */
function useLayer({ entities, cells, scope, materialPatterns }: WallDepthProps): Layer {
  const parts = useSameItems(
    entities.flatMap((entity) => {
      const shaped = cellOf(entity, cells) ?? entity;
      return shaped.polygon === undefined ? [] : [entity, shaped];
    }),
  );
  return useMemo(() => layerOf(parts, scope, materialPatterns), [parts, scope, materialPatterns]);
}

function FacePath({ faces }: { faces: Faces }) {
  const path = useRef<SVGPathElement>(null);
  const { edges, fill } = faces;
  useLeaning(
    useCallback(
      (view: LeanView) => path.current!.setAttribute('d', facePath(edges, view)),
      [edges],
    ),
  );
  // The line round them hides the seams between shades, and to the top.
  return (
    <path
      ref={path}
      className="wall-face"
      style={{ fill, stroke: fill }}
      strokeWidth={1}
      vectorEffect="non-scaling-stroke"
    />
  );
}

/** What is drawn at the height of the walls' tops: magnified about the middle of the view. */
function Raised({ children }: { children: ReactNode }) {
  const group = useRef<SVGGElement>(null);
  useLeaning(
    useCallback(({ c, s }: LeanView) => {
      const matrix = `matrix(${s} 0 0 ${s} ${c.x * (1 - s)} ${c.y * (1 - s)})`;
      group.current!.setAttribute('transform', matrix);
    }, []),
  );
  return (
    <g ref={group} className="wall-tops" pointerEvents="none" aria-hidden="true">
      {children}
    </g>
  );
}

function TopPath({ tops }: { tops: Tops }) {
  const { d, fill, grey } = tops;
  return (
    <>
      <path
        className="wall-top"
        data-remembered-top={grey ? 'true' : undefined}
        d={d}
        fill={fill}
        stroke="#2b2d31"
        strokeWidth={1}
        vectorEffect="non-scaling-stroke"
      />
      {/* Half the page's background over it, not see-through: a face under it would show. */}
      {grey && (
        <path
          className="wall-grey"
          d={d}
          style={{ fill: 'var(--paper)', stroke: 'var(--paper)' }}
          opacity={0.5}
          strokeWidth={1}
          vectorEffect="non-scaling-stroke"
        />
      )}
    </>
  );
}

function Ring({ points, className }: { points: string; className: string }) {
  return (
    <polygon
      className={className}
      points={points}
      fill="none"
      stroke="currentColor"
      strokeWidth={className === 'wall-focus-ring' ? 2 : 3}
      strokeDasharray={className === 'highlight-ring' ? '4 3' : undefined}
      vectorEffect="non-scaling-stroke"
    />
  );
}

/** Which walls are picked out. */
export interface PickedWalls {
  selectedId?: string | null;
  highlightId?: string | null;
  focusedId?: string | null;
}

function Rings({ outlines, picked }: { outlines: Layer['outlines']; picked: PickedWalls }) {
  const { selectedId, highlightId, focusedId } = picked;
  const rings = [
    { id: focusedId, className: 'wall-focus-ring' },
    { id: highlightId === selectedId ? null : highlightId, className: 'highlight-ring' },
    { id: selectedId, className: 'selected-ring' },
  ];
  return rings.map(({ id, className }) => {
    const points = id ? outlines.get(id) : undefined;
    return points && <Ring key={className} points={points} className={className} />;
  });
}

interface WallDepthProps {
  entities: Resource[];
  cells?: Cells;
  scope: string;
  materialPatterns?: MaterialPatterns;
}

interface Between {
  children: ReactNode;
}

/** `children` go between the faces and the tops: a top covers what of them is behind it. */
export function WallDepth({ children, ...props }: WallDepthProps & PickedWalls & Between) {
  const { faces, tops, outlines } = useLayer(props);
  return (
    <>
      <g className="wall-faces" pointerEvents="none" aria-hidden="true">
        {faces.map((each) => (
          <FacePath key={each.key} faces={each} />
        ))}
      </g>
      {children}
      <Raised>
        {tops.map((each) => (
          <TopPath key={each.key} tops={each} />
        ))}
        <Rings outlines={outlines} picked={props} />
      </Raised>
    </>
  );
}

/**
 * What is on a wall at `at`: drawn as ever, then moved by what a point `height` of the way up the wall is (1: with
 * the top).
 */
export function OnWall({
  at,
  height,
  children,
}: {
  at: Point;
  height: number;
  children: ReactNode;
}) {
  const group = useRef<SVGGElement>(null);
  const { x, y } = at;
  useLeaning(
    useCallback(
      ({ c, s }: LeanView) => {
        const by = (s - 1) * height;
        group.current!.setAttribute('transform', `translate(${(x - c.x) * by} ${(y - c.y) * by})`);
      },
      [x, y, height],
    ),
  );
  return (
    <g ref={group} className="on-wall">
      {children}
    </g>
  );
}
