import { memo } from 'react';
import type { Resource } from '../resources/cache.ts';
import type { Range, RangeKind } from './ranges.ts';
import { entityPoint, toSvg } from './shapes.ts';

/** The circles of one creature. */
export interface ShownRanges {
  id: string;
  ranges: readonly Range[];
}

const WORDS: Record<RangeKind, string> = {
  sight: 'Sight',
  attack: 'Attack reach',
  throw: 'Throw range',
};

const Circles = memo(function Circles({
  ranges,
  x,
  y,
}: {
  ranges: readonly Range[];
  x: number;
  y: number;
}) {
  return (
    <g className="range-rings" aria-hidden="true">
      {ranges.map(({ kind, radius }) => (
        <circle key={kind} className="range-ring" data-range={kind} cx={x} cy={y} r={radius} />
      ))}
    </g>
  );
});

/** Round where the creature is drawn, so they move with its mark. */
export function RangeRings({ shown, entities }: { shown: ShownRanges; entities: Resource[] }) {
  const entity = entities.find((each) => each.id === shown.id);
  const at = entity && entityPoint(entity);
  if (!at) return null;
  return <Circles ranges={shown.ranges} {...toSvg(at)} />;
}

/** Which circle is which: each with its line, as on the map. */
export function RangeLegend({ shown }: { shown: ShownRanges }) {
  return (
    <ul className="range-legend" aria-label="Circles on the map">
      {shown.ranges.map(({ kind }) => (
        <li key={kind}>
          <svg width="28" height="6" aria-hidden="true">
            <line className="range-ring" data-range={kind} x1="1" y1="3" x2="27" y2="3" />
          </svg>
          {WORDS[kind]}
        </li>
      ))}
    </ul>
  );
}
