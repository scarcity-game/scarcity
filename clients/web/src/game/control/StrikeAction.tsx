import { formatRoughQuantity } from '../../format/units.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../views/GamesView.tsx';
import { ActionError } from './ActionError.tsx';
import { OddsText } from './OddsText.tsx';
import { targetsInReach, type InReach } from './inReach.ts';
import { useActionPost } from './useActionPost.ts';
import { useStrikeOdds } from './useStrikeOdds.ts';

interface Props {
  entity: Resource;
  myTurn: boolean;
  view: ReadonlyMap<string, Resource>;
  /** The selection, which is the target when it can be struck. */
  selectedId: string | null;
  onSelect: (entityId: string) => void;
}

function TargetSelect(props: {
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

/** The action bar's `strike`: at the selected entity if it is within reach, else at the nearest that is; no button with none. */
export function StrikeAction({ entity, myTurn, view, selectedId, onSelect }: Props) {
  const action = useActionPost(entity, myTurn);
  const targets = targetsInReach(entity, view);
  const selected = targets.find((each) => each.entity.id === selectedId) ?? targets[0];
  const target = selected?.entity;
  const odds = useStrikeOdds(entity, target, myTurn);
  if (target === undefined) return <ActionError entity={entity} error={action.error} />;
  return (
    <div className="strike-control" role="group" aria-label="Strike">
      <button
        type="button"
        disabled={!action.ready}
        onClick={() => action.post({ type: 'strike', params: { target: target.id } })}
      >
        Strike
      </button>
      <TargetSelect targets={targets} target={target} onSelect={onSelect} />
      {odds && <OddsText odds={odds} />}
      <ActionError entity={entity} error={action.error} />
    </div>
  );
}
