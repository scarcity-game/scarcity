import { exactNumber, exactQuantity, formatNumber, formatQuantity } from '../../format/units.ts';
import {
  draughtWords,
  enchantmentWords,
  procWords,
  type Worded,
} from '../../format/effectWords.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';
import type { ItemActionType } from '../../api/intents.ts';
import type { Option } from '../../api/options.ts';
import { ActionError } from './ActionError.tsx';
import { choicesOf, startable } from './choices.ts';
import { carriedItems, filling, isEquipped, slotLabel, slotsOf, textList } from './itemRules.ts';
import { useActionPost } from './useActionPost.ts';

interface Props {
  kind: 'inventory' | 'equipment' | 'stash';
  /** The stash, for its own window. */
  stash?: Resource;
  entity: Resource;
  view: ReadonlyMap<string, Resource>;
  options: readonly Option[];
  myTurn: boolean;
  /** Opens an item's own window. */
  onOpen: (id: string) => void;
}

/** What the buttons of a panel need: may the entity do it now, and post it; an item's name opens it. */
interface Doing {
  /** Posts `type` on `item`. */
  run: (type: ItemActionType, item: string) => void;
  /** It is the entity's turn, and nothing is in flight. */
  ready: boolean;
  /** The items that `type` could start on now, as the server says. */
  itemsFor: (type: ItemActionType) => Resource[];
  open: (item: string) => void;
}

/** "3 ×" for a count item, its mass otherwise; the exact value on hover. */
function Amount({ item }: { item: Resource }) {
  const { count, mass } = item;
  let shown = '';
  let exact: string | undefined;
  if (typeof count === 'number') {
    shown = `${formatNumber(count)} ×`;
    exact = exactNumber(count);
  } else if (typeof mass === 'number') {
    shown = formatQuantity(mass, 'mass');
    exact = exactQuantity(mass, 'mass');
  }
  return (
    <span className="item-amount" title={exact}>
      {shown}
    </span>
  );
}

function ItemName({ item, doing }: { item: Resource; doing: Doing }) {
  return (
    <button type="button" className="item-name" onClick={() => doing.open(item.id)}>
      {resourceName(item)}
    </button>
  );
}

function ActionButton(props: {
  doing: Doing;
  type: ItemActionType;
  item: Resource;
  label: string;
}) {
  const { doing, type, item, label } = props;
  if (!doing.itemsFor(type).includes(item)) return null;
  return (
    <button
      type="button"
      disabled={!doing.ready}
      aria-label={`${label} ${resourceName(item)}`}
      onClick={() => doing.run(type, item.id)}
    >
      {label}
    </button>
  );
}

const ITEM_ACTIONS: readonly { type: ItemActionType; label: string }[] = [
  { type: 'pick-up', label: 'Pick up' },
  { type: 'drink', label: 'Drink' },
  { type: 'equip', label: 'Equip' },
  { type: 'unequip', label: 'Unequip' },
  { type: 'drop', label: 'Drop' },
];

/** What an item does: when drunk, worn or struck with. */
function Does({ words }: { words: Worded | null }) {
  if (!words) return null;
  return (
    <span className="item-draught" title={words.title}>
      {words.value}
    </span>
  );
}

function ItemRow({ item, doing }: { item: Resource; doing: Doing }) {
  const slots = textList(item, 'slots')
    .map((slot) => slotLabel(slot))
    .join(', ');
  return (
    <li>
      <Amount item={item} /> <ItemName item={item} doing={doing} />
      {isEquipped(item) && <span className="item-equipped"> equipped: {slots}</span>}
      <Does words={draughtWords(item) ?? enchantmentWords(item)} />
      <Does words={procWords(item)} />
      <span className="item-buttons">
        {ITEM_ACTIONS.map((action) => (
          <ActionButton key={action.type} {...{ ...action, doing, item }} />
        ))}
      </span>
    </li>
  );
}

function ItemList({ items, doing }: { items: Resource[]; doing: Doing }) {
  return (
    <ul className="items-list">
      {items.map((item) => (
        <ItemRow key={item.id} item={item} doing={doing} />
      ))}
    </ul>
  );
}

function Inventory(props: Pick<Props, 'entity' | 'view'> & { doing: Doing }) {
  const { entity, view, doing } = props;
  const carried = carriedItems(entity, view);
  const ground = doing.itemsFor('pick-up');
  return (
    <>
      {carried.length === 0 ? (
        <p className="items-empty">Carrying nothing.</p>
      ) : (
        <ItemList items={carried} doing={doing} />
      )}
      <h4>On the ground</h4>
      {ground.length === 0 ? (
        <p className="items-empty">Nothing within reach.</p>
      ) : (
        <ItemList items={ground} doing={doing} />
      )}
    </>
  );
}

function Equipment(props: Pick<Props, 'entity' | 'view'> & { doing: Doing }) {
  const { entity, view, doing } = props;
  const slots = slotsOf(entity);
  if (slots.length === 0) return <p className="items-empty">This creature can wear nothing.</p>;
  const carried = carriedItems(entity, view);
  return (
    <ul className="items-list equipment-slots">
      {slots.map((slot) => {
        const item = filling(slot, carried);
        return (
          <li key={slot}>
            <span className="slot-label">{slotLabel(slot)}</span>{' '}
            {item ? (
              <>
                <ItemName item={item} doing={doing} />{' '}
                <ActionButton doing={doing} type="unequip" item={item} label="Unequip" />
              </>
            ) : (
              <span className="items-empty">empty</span>
            )}
          </li>
        );
      })}
    </ul>
  );
}

/** What lies in a stash, each to take when it is in reach. */
function Stash({
  stash,
  view,
  doing,
}: {
  stash: Resource | undefined;
  view: Props['view'];
  doing: Doing;
}) {
  const items = stash ? carriedItems(stash, view) : [];
  if (items.length === 0) return <p className="items-empty">Nothing left here.</p>;
  const near = items.some((item) => doing.itemsFor('pick-up').includes(item));
  return (
    <>
      <ItemList items={items} doing={doing} />
      {!near && <p className="items-empty">Out of reach.</p>}
    </>
  );
}

/** What the entity carries and what lies within reach, what it wears, or what is in a stash; the buttons post the item actions. */
export function ItemsPanel({ kind, stash, entity, view, options, myTurn, onOpen }: Props) {
  const actions = useActionPost(entity, myTurn);
  const doing: Doing = {
    open: onOpen,
    run: (type, item) => actions.post({ type, params: { item } }),
    ready: actions.ready,
    itemsFor: (type) => startable(choicesOf(options, type, 'item', view)).map(({ aim }) => aim),
  };
  return (
    <div className="items-panel">
      {kind === 'inventory' && <Inventory entity={entity} view={view} doing={doing} />}
      {kind === 'equipment' && <Equipment entity={entity} view={view} doing={doing} />}
      {kind === 'stash' && <Stash stash={stash} view={view} doing={doing} />}
      <ActionError entity={entity} error={actions.error} />
    </div>
  );
}
