import { memo } from 'react';
import { healthBand, healthOf, healthShare } from '../game/health.ts';
import { isRemembered, type Resource } from '../resources/cache.ts';
import { drawnRadius } from '../sprites/choice.ts';
import { entityPoint, toSvg } from './shapes.ts';

// Metres, so the bars scale with the map. A small creature's bar is still wide enough to read.
const MIN_WIDTH = 0.5;
const HEIGHT = 0.15;
const GAP = 0.06;

const CREATURES: readonly unknown[] = ['mob', 'npc', 'player'];

const HealthBar = memo(function HealthBar({ entity }: { entity: Resource }) {
  const health = healthOf(entity);
  const share = health && healthShare(health);
  const position = entityPoint(entity);
  if (share === null || !position) return null;
  const { x, y } = toSvg(position);
  const radius = drawnRadius(entity);
  const width = Math.max(2 * radius, MIN_WIDTH);
  const box = { x: x - width / 2, y: y - radius - GAP - HEIGHT, height: HEIGHT };
  return (
    <g data-health-of={entity.id} data-band={healthBand(share)}>
      <rect className="health-track" {...box} width={width} vectorEffect="non-scaling-stroke" />
      <rect className="health-fill" {...box} width={width * share} />
    </g>
  );
});

/** A bar over each creature in sight but the user's own, whose bar is in the controls. Over every mark, and see-through. */
export function HealthBars({ entities, ownId }: { entities: Resource[]; ownId?: string }) {
  return (
    <g className="health-bars" aria-hidden="true" pointerEvents="none">
      {entities
        .filter((entity) => entity.id !== ownId && CREATURES.includes(entity.entityKind))
        .filter((entity) => !isRemembered(entity))
        .map((entity) => (
          <HealthBar key={entity.id} entity={entity} />
        ))}
    </g>
  );
}
