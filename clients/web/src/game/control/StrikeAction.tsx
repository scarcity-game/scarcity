import { strikeOddsPath } from '../../api/odds.ts';
import type { Option } from '../../api/options.ts';
import type { Resource } from '../../resources/cache.ts';
import { ActionError } from './ActionError.tsx';
import { choicesOf, chosenOf, startable } from './choices.ts';
import { OddsText } from './OddsText.tsx';
import { TargetSelect } from './TargetSelect.tsx';
import { useActionPost } from './useActionPost.ts';
import { useOdds } from './useOdds.ts';

interface Props {
  entity: Resource;
  myTurn: boolean;
  view: ReadonlyMap<string, Resource>;
  options: readonly Option[];
  /** The selection, which is the target when it can be struck. */
  selectedId: string | null;
  onSelect: (entityId: string) => void;
}

/** The action bar's `strike`: at the selected entity if it is within reach, else at the nearest that is; no button with none. */
export function StrikeAction(props: Props) {
  const { entity, myTurn, view, options, selectedId, onSelect } = props;
  const action = useActionPost(entity, myTurn);
  const targets = startable(choicesOf(options, 'strike', 'target', view));
  const chosen = chosenOf(targets, selectedId);
  const target = chosen?.aim;
  const path = myTurn && target ? strikeOddsPath(entity.id, target.id) : null;
  const odds = useOdds(path, `${entity.version} ${target?.version}`);
  if (chosen === undefined) return <ActionError entity={entity} error={action.error} />;
  const { type, params } = chosen.option;
  return (
    <div className="attack-control" role="group" aria-label="Strike">
      <button type="button" disabled={!action.ready} onClick={() => action.post({ type, params })}>
        Strike
      </button>
      <TargetSelect targets={targets} target={chosen.aim} onSelect={onSelect} />
      {odds && <OddsText odds={odds} />}
      <ActionError entity={entity} error={action.error} />
    </div>
  );
}
