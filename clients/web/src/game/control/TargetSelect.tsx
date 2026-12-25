import { formatRoughQuantity } from '../../format/units.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../views/GamesView.tsx';
import type { InReach } from './inReach.ts';

/** Picks what is attacked, among `targets`. */
export function TargetSelect(props: {
  targets: InReach[];
  target: Resource;
  onSelect: (entityId: string) => void;
}) {
  return (
    <select
      aria-label="Target"
      value={props.target.id}
      onChange={(event) => props.onSelect(event.target.value)}
    >
      {props.targets.map(({ entity, distance }) => (
        <option key={entity.id} value={entity.id}>
          {resourceName(entity)}, {formatRoughQuantity(Math.max(distance, 0), 'length')}
        </option>
      ))}
    </select>
  );
}
