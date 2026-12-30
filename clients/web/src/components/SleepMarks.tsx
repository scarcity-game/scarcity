import { memo } from 'react';
import type { Resource } from '../resources/cache.ts';
import { drawnRadius, isAsleep } from '../sprites/choice.ts';
import { entityPoint, toSvg } from './shapes.ts';

/** Two Zs rising to the right, in metres from the first one's lower left corner. */
const ZS = 'M0 -0.16h0.16l-0.16 0.16h0.16M0.2 -0.44h0.24l-0.24 0.24h0.24';

/** Past the end of a small creature's health bar, in metres from its middle. */
const BAR_END = 0.3;

const SleepMark = memo(function SleepMark({ entity }: { entity: Resource }) {
  const position = entityPoint(entity);
  if (!position) return null;
  const { x, y } = toSvg(position);
  const radius = drawnRadius(entity);
  const right = x + Math.max(radius, BAR_END);
  return (
    <g data-asleep={entity.id} transform={`translate(${right} ${y - radius})`}>
      <path className="sleep-outline" d={ZS} vectorEffect="non-scaling-stroke" />
      <path className="sleep-zs" d={ZS} vectorEffect="non-scaling-stroke" />
    </g>
  );
});

/** "zz" beside each creature seen asleep; not beside a remembered one, which may have woken since. */
export function SleepMarks({ entities }: { entities: Resource[] }) {
  return (
    <g aria-hidden="true" pointerEvents="none">
      {entities
        .filter((entity) => isAsleep(entity))
        .map((entity) => (
          <SleepMark key={entity.id} entity={entity} />
        ))}
    </g>
  );
}
