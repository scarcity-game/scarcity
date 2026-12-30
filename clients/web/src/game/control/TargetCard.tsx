import { exactNumber, exactQuantity, formatLevel, formatQuantity } from '../../format/units.ts';
import { metresBetween } from '../../inspector/childOrder.ts';
import type { Resource } from '../../resources/cache.ts';
import { finiteNumber } from '../../resources/fields.ts';
import { resourceName } from '../../resources/resourceName.ts';
import { isAsleep } from '../../sprites/choice.ts';
import { HealthMeter } from './UnitFrame.tsx';

interface TargetCardProps {
  own: Resource;
  target: Resource | undefined;
  /** Metres from edge to edge, as a strike measures them; by their middles without. */
  distance: number | undefined;
  now: number | undefined;
}

function Level({ creature }: { creature: Resource }) {
  const level = finiteNumber(creature.level);
  if (level === undefined) return null;
  return <span title={exactNumber(level)}>level {formatLevel(level).replace(/ \(.*/, '')}</span>;
}

/** Whom the actions are aimed at. It keeps its place when there is nobody. */
export function TargetCard({ own, target, distance, now }: TargetCardProps) {
  const metres = target ? (distance ?? metresBetween(own, target)) : null;
  return (
    <section className="target-card" aria-label="Target">
      {target ? (
        <>
          <div className="target-title">
            <strong>{resourceName(target)}</strong>
            <Level creature={target} />
            {isAsleep(target) && <span>asleep</span>}
            {metres !== null && (
              <span className="target-distance" title={exactQuantity(metres, 'length')}>
                {formatQuantity(metres, 'length')}
              </span>
            )}
          </div>
          <HealthMeter entity={target} now={now} />
        </>
      ) : (
        <p>No creature in sight</p>
      )}
    </section>
  );
}
