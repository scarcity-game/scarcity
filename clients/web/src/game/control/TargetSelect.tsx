import { exactQuantity, formatRoughQuantity } from '../../format/units.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';
import type { InReach } from './inReach.ts';

function exactDistance(distance: number): string {
  return exactQuantity(Math.max(distance, 0), 'length');
}

/** Picks what is attacked, among `targets`. The exact distance is the title of the closed select too: not every browser shows an option's. */
export function TargetSelect(props: {
  targets: InReach[];
  target: Resource;
  onSelect: (entityId: string) => void;
}) {
  const chosen = props.targets.find(({ entity }) => entity.id === props.target.id);
  return (
    <select
      aria-label="Target"
      value={props.target.id}
      title={chosen && exactDistance(chosen.distance)}
      onChange={(event) => props.onSelect(event.target.value)}
    >
      {props.targets.map(({ entity, distance }) => (
        <option key={entity.id} value={entity.id} title={exactDistance(distance)}>
          {resourceName(entity)}, {formatRoughQuantity(Math.max(distance, 0), 'length')}
        </option>
      ))}
    </select>
  );
}
