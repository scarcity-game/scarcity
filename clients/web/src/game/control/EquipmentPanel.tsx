import type { GearChange } from '../../api/sheet.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';
import { GearPreview } from './GearPreview.tsx';
import { ItemName } from './ItemName.tsx';
import { carriedItems, filling, isEquipped, slotLabel, slotsOf, textList } from './itemRules.ts';

/** The item whose change is previewed, and the slot it was picked in; without one, its first. */
export interface Picked {
  item: string;
  slot?: string;
}

interface Props {
  entity: Resource;
  view: ReadonlyMap<string, Resource>;
  picked?: Picked;
  onPick: (picked: Picked | undefined) => void;
  onOpen: (id: string) => void;
  ready: boolean;
  /** The items that `type` could start on now, as the server says. */
  itemsFor: (type: GearChange['type']) => Resource[];
  run: (type: GearChange['type'], item: string) => void;
}

function changeOf(item: Resource): GearChange['type'] {
  return isEquipped(item) ? 'unequip' : 'equip';
}

/** Whether `item`'s preview belongs in `slot`. */
function isShownIn(slot: string, item: Resource, picked: Picked): boolean {
  return item.id === picked.item && slot === (picked.slot ?? textList(item, 'slots')[0]);
}

/** An item in a slot's row: its name, and the button that previews the change, when there is one. */
function Gear({ item, slot, ...props }: Props & { item: Resource; slot: string }) {
  const { picked, onPick, onOpen, itemsFor } = props;
  const change = changeOf(item);
  const on = picked !== undefined && isShownIn(slot, item, picked);
  const words = change === 'equip' ? 'with' : 'without';
  return (
    <>
      <ItemName item={item} onOpen={onOpen} />
      {itemsFor(change).includes(item) && (
        <button
          type="button"
          className="gear-compare"
          aria-pressed={on}
          aria-label={`Compare ${words} ${resourceName(item)}`}
          onClick={() => onPick(on ? undefined : { item: item.id, slot })}
        >
          Compare
        </button>
      )}
    </>
  );
}

/** The preview of what was picked in this slot; none once it can't be done any more. */
function SlotPreview({ slot, items, ...props }: Props & { slot: string; items: Resource[] }) {
  const { picked, itemsFor } = props;
  const item = picked && items.find((each) => isShownIn(slot, each, picked));
  if (!item || !itemsFor(changeOf(item)).includes(item)) return null;
  const { entity, view, ready, run } = props;
  return <GearPreview {...{ entity, item, view, ready, run }} type={changeOf(item)} />;
}

/** What is worn in the slot, and what is carried that would go there. */
function Slot({ slot, ...props }: Props & { slot: string }) {
  const carried = carriedItems(props.entity, props.view);
  const worn = filling(slot, carried);
  const fitting = props.itemsFor('equip').filter((item) => textList(item, 'slots').includes(slot));
  return (
    <li>
      <span className="slot-label">{slotLabel(slot)}</span>
      {worn ? (
        <Gear {...props} slot={slot} item={worn} />
      ) : (
        <span className="items-empty">empty</span>
      )}
      {fitting.length > 0 && (
        <ul className="slot-candidates" aria-label={`Carried for ${slotLabel(slot)}`}>
          {fitting.map((item) => (
            <li key={item.id}>
              <Gear {...props} slot={slot} item={item} />
            </li>
          ))}
        </ul>
      )}
      <SlotPreview {...props} slot={slot} items={worn ? [worn, ...fitting] : fitting} />
    </li>
  );
}

/** What the creature wears, slot by slot, and what equipping or taking off would change. */
export function EquipmentPanel(props: Props) {
  const slots = slotsOf(props.entity);
  if (slots.length === 0) return <p className="items-empty">This creature can wear nothing.</p>;
  return (
    <ul className="items-list equipment-slots">
      {slots.map((slot) => (
        <Slot key={slot} {...props} slot={slot} />
      ))}
    </ul>
  );
}
