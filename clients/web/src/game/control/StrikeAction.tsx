import { strikeOddsPath } from '../../api/odds.ts';
import type { Resource } from '../../resources/cache.ts';
import { ActionError } from './ActionError.tsx';
import { targetsInReach } from './inReach.ts';
import { OddsText } from './OddsText.tsx';
import { TargetSelect } from './TargetSelect.tsx';
import { useActionPost } from './useActionPost.ts';
import { useOdds } from './useOdds.ts';

interface Props {
  entity: Resource;
  myTurn: boolean;
  view: ReadonlyMap<string, Resource>;
  /** The selection, which is the target when it can be struck. */
  selectedId: string | null;
  onSelect: (entityId: string) => void;
}

/** The action bar's `strike`: at the selected entity if it is within reach, else at the nearest that is; no button with none. */
export function StrikeAction({ entity, myTurn, view, selectedId, onSelect }: Props) {
  const action = useActionPost(entity, myTurn);
  const targets = targetsInReach(entity, view);
  const selected = targets.find((each) => each.entity.id === selectedId) ?? targets[0];
  const target = selected?.entity;
  const path = myTurn && target ? strikeOddsPath(entity.id, target.id) : null;
  const odds = useOdds(path, `${entity.version} ${target?.version}`);
  if (selected === undefined) return <ActionError entity={entity} error={action.error} />;
  return (
    <div className="attack-control" role="group" aria-label="Strike">
      <button
        type="button"
        disabled={!action.ready}
        onClick={() => action.post({ type: 'strike', params: { target: selected.entity.id } })}
      >
        Strike
      </button>
      <TargetSelect targets={targets} target={selected.entity} onSelect={onSelect} />
      {odds && <OddsText odds={odds} />}
      <ActionError entity={entity} error={action.error} />
    </div>
  );
}
