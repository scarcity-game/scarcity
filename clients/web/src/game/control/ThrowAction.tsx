import { type ReactNode, useState } from 'react';
import { throwOddsPath, type ThrowOdds } from '../../api/odds.ts';
import type { Option } from '../../api/options.ts';
import { formatNumber, formatQuantity } from '../../format/units.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';
import { ActionError } from './ActionError.tsx';
import { choicesOf, chosenOf, type Choice } from './choices.ts';
import { OddsText } from './OddsText.tsx';
import { TargetSelect } from './TargetSelect.tsx';
import { useActionPost } from './useActionPost.ts';
import { useOdds } from './useOdds.ts';

interface Props {
  entity: Resource;
  myTurn: boolean;
  view: ReadonlyMap<string, Resource>;
  options: readonly Option[];
  /** The selection, which is the target when it can be thrown at. */
  selectedId: string | null;
  onSelect: (entityId: string) => void;
}

/** "pebble (12)"; "dagger, equipped". */
function itemLabel(item: Resource): string {
  const count = typeof item.count === 'number' ? ` (${formatNumber(item.count)})` : '';
  return `${resourceName(item)}${count}${item.equipped === true ? ', equipped' : ''}`;
}

function ItemSelect(props: { items: Resource[]; item: Resource; onPick: (id: string) => void }) {
  return (
    <select
      aria-label="Item"
      value={props.item.id}
      onChange={(event) => props.onPick(event.target.value)}
    >
      {props.items.map((item) => (
        <option key={item.id} value={item.id}>
          {itemLabel(item)}
        </option>
      ))}
    </select>
  );
}

/** What to throw and at whom: the picked item and the selected target, else the first of each. */
function useAim({ options, view, selectedId }: Props) {
  const [picked, setPicked] = useState<string | null>(null);
  const items = [...new Set(choicesOf(options, 'throw', 'item', view).map(({ aim }) => aim))];
  const item = items.find((each) => each.id === picked) ?? items[0];
  const targets = choicesOf(options, 'throw', 'target', view).filter(
    ({ option }) => option.params.item === item?.id && option.refusal !== 'in-the-way',
  );
  return { items, targets, item, chosen: chosenOf(targets, selectedId), setPicked };
}

/** The odds, or that the target is too far. */
function Outlook({ odds, option }: { odds: ThrowOdds | null; option: Option }) {
  if (option.refusal === undefined) return odds && <OddsText odds={odds} />;
  return (
    <span className="attack-odds">
      out of range, it flies {formatQuantity(option.reach ?? 0, 'length')}
    </span>
  );
}

/** Throws `item` at whom is `chosen`, unless the server says it is out of range; `children` pick the two. */
function ThrowControl(props: Props & { item: Resource; chosen: Choice; children: ReactNode }) {
  const { entity, myTurn, item, chosen } = props;
  const { option, aim: target } = chosen;
  const { type, params } = option;
  const action = useActionPost(entity, myTurn);
  const path = myTurn ? throwOddsPath(entity.id, target.id, item.id) : null;
  const versions = `${entity.version} ${target.version} ${item.version}`;
  const odds = useOdds<ThrowOdds>(path, versions);
  return (
    <div className="attack-control" role="group" aria-label="Throw">
      <button
        type="button"
        disabled={!action.ready || option.refusal !== undefined}
        onClick={() => action.post({ type, params })}
      >
        Throw
      </button>
      {props.children}
      <Outlook odds={odds} option={option} />
      <ActionError entity={entity} error={action.error} />
    </div>
  );
}

/** The action bar's `throw`: a throwable item it carries at a creature in sight; nothing with either missing. */
export function ThrowAction(props: Props) {
  const { items, targets, item, chosen, setPicked } = useAim(props);
  if (!item || !chosen) return null;
  return (
    <ThrowControl {...props} item={item} chosen={chosen}>
      <ItemSelect items={items} item={item} onPick={setPicked} />
      <TargetSelect targets={targets} target={chosen.aim} onSelect={props.onSelect} />
    </ThrowControl>
  );
}
