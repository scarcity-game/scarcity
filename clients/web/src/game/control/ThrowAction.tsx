import { type ReactNode, useState } from 'react';
import { throwOddsPath, type ThrowOdds } from '../../api/odds.ts';
import { formatNumber, formatQuantity } from '../../format/units.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';
import { ActionError } from './ActionError.tsx';
import { targetsInSight } from './inReach.ts';
import { throwableItems } from './itemRules.ts';
import { OddsText } from './OddsText.tsx';
import { TargetSelect } from './TargetSelect.tsx';
import { useActionPost } from './useActionPost.ts';
import { useOdds } from './useOdds.ts';

interface Props {
  entity: Resource;
  myTurn: boolean;
  view: ReadonlyMap<string, Resource>;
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
function useAim({ entity, view, selectedId }: Props) {
  const [picked, setPicked] = useState<string | null>(null);
  const items = throwableItems(entity, view);
  const targets = targetsInSight(entity, view);
  const item = items.find((each) => each.id === picked) ?? items[0];
  const target = (targets.find((each) => each.entity.id === selectedId) ?? targets[0])?.entity;
  return { items, targets, item, target, setPicked };
}

/** The odds, or that the target is too far. */
function Outlook({ odds }: { odds: ThrowOdds }) {
  if (odds.distance <= odds.range) return <OddsText odds={odds} />;
  return (
    <span className="attack-odds">
      out of range, it flies {formatQuantity(odds.range, 'length')}
    </span>
  );
}

/** Throws `item` at `target`, unless the server says it is out of range; `children` pick the two. */
function ThrowControl(props: Props & { item: Resource; target: Resource; children: ReactNode }) {
  const { entity, myTurn, item, target } = props;
  const action = useActionPost(entity, myTurn);
  const path = myTurn ? throwOddsPath(entity.id, target.id, item.id) : null;
  const versions = `${entity.version} ${target.version} ${item.version}`;
  const odds = useOdds<ThrowOdds>(path, versions);
  const tooFar = odds !== null && odds.distance > odds.range;
  const actionSpec = { type: 'throw', params: { item: item.id, target: target.id } };
  return (
    <div className="attack-control" role="group" aria-label="Throw">
      <button
        type="button"
        disabled={!action.ready || tooFar}
        onClick={() => action.post(actionSpec)}
      >
        Throw
      </button>
      {props.children}
      {odds && <Outlook odds={odds} />}
      <ActionError entity={entity} error={action.error} />
    </div>
  );
}

/** The action bar's `throw`: a throwable item it carries at a creature in sight; nothing with either missing. */
export function ThrowAction(props: Props) {
  const { items, targets, item, target, setPicked } = useAim(props);
  if (!item || !target) return null;
  return (
    <ThrowControl {...props} item={item} target={target}>
      <ItemSelect items={items} item={item} onPick={setPicked} />
      <TargetSelect targets={targets} target={target} onSelect={props.onSelect} />
    </ThrowControl>
  );
}
