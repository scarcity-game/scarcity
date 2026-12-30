import { memo } from 'react';
import { THREAT_GRADES } from '../api/threats.ts';
import { useThreat } from '../game/threats.ts';
import { healthBand, healthOf, healthShare } from '../game/health.ts';
import { isRemembered, type Resource } from '../resources/cache.ts';
import { drawnRadius } from '../sprites/choice.ts';
import { entityPoint, toSvg } from './shapes.ts';

// Metres, so the bars scale with the map. A small creature's bar is still wide enough to read.
const MIN_WIDTH = 0.5;
const HEIGHT = 0.15;
const GAP = 0.06;

const CREATURES: readonly unknown[] = ['mob', 'npc', 'player'];

const PIP = 0.14;

/** How dangerous it is to the user's entity: one pip for easy to four for deadly, over its bar. */
function ThreatPips({ id, x, top }: { id: string; x: number; top: number }) {
  const grade = useThreat(id)?.threat;
  if (grade === undefined) return null;
  const count = THREAT_GRADES.indexOf(grade) + 1;
  const left = x - ((1.5 * count - 0.5) * PIP) / 2;
  return (
    <g className="threat-pips" data-threat={grade}>
      {THREAT_GRADES.slice(0, count).map((each, i) => (
        <rect key={each} x={left + 1.5 * i * PIP} y={top - 1.5 * PIP} width={PIP} height={PIP} />
      ))}
    </g>
  );
}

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
      <ThreatPips id={entity.id} x={x} top={box.y} />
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
