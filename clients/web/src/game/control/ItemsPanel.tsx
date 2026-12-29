import { exactNumber, exactQuantity, formatNumber, formatQuantity } from '../../format/units.ts';
import { draughtWords, enchantmentWords } from '../../format/effectWords.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';
import type { ItemActionType } from '../../api/intents.ts';
import {
  canEquip,
  carriedItems,
  filling,
  groundItems,
  isEquipped,
  slotLabel,
  slotsOf,
  textList,
} from './itemRules.ts';
import { useActionPost } from './useActionPost.ts';

export type ItemsPanelKind = 'inventory' | 'equipment';

interface Props {
  kind: ItemsPanelKind;
  entity: Resource;
  view: ReadonlyMap<string, Resource>;
  myTurn: boolean;
}

/** What the buttons of a panel need: may the entity do it now, and post it. */
interface Doing {
  /** Posts `type` on `item`. */
  run: (type: ItemActionType, item: string) => void;
  /** It is the entity's turn, nothing is in flight, and the entity has this action, or a potion offers it. */
  can: (type: ItemActionType) => boolean;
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

function ActionButton(props: {
  doing: Doing;
  type: ItemActionType;
  item: Resource;
  label: string;
}) {
  const { doing, type, item, label } = props;
  return (
    <button
      type="button"
      disabled={!doing.can(type)}
      aria-label={`${label} ${resourceName(item)}`}
      onClick={() => doing.run(type, item.id)}
    >
      {label}
    </button>
  );
}

/** What can be done with an item: one on the ground is picked up, one carried is used or dropped. */
function ItemButtons({ item, entity, doing, ground }: RowProps) {
  if (ground) {
    return <ActionButton doing={doing} type="pick-up" item={item} label="Pick up" />;
  }
  return (
    <>
      {draughtWords(item) && <ActionButton doing={doing} type="drink" item={item} label="Drink" />}
      {canEquip(item, entity) && (
        <ActionButton doing={doing} type="equip" item={item} label="Equip" />
      )}
      {isEquipped(item) && (
        <ActionButton doing={doing} type="unequip" item={item} label="Unequip" />
      )}
      <ActionButton doing={doing} type="drop" item={item} label="Drop" />
    </>
  );
}

interface RowProps {
  item: Resource;
  entity: Resource;
  doing: Doing;
  ground: boolean;
}

function ItemRow(props: RowProps) {
  const { item } = props;
  const slots = textList(item, 'slots')
    .map((slot) => slotLabel(slot))
    .join(', ');
  const does = draughtWords(item) ?? enchantmentWords(item);
  return (
    <li>
      <Amount item={item} /> {resourceName(item)}
      {isEquipped(item) && <span className="item-equipped"> equipped: {slots}</span>}
      {does && (
        <span className="item-draught" title={does.title}>
          {does.value}
        </span>
      )}
      <span className="item-buttons">
        <ItemButtons {...props} />
      </span>
    </li>
  );
}

function ItemList(props: { items: Resource[]; entity: Resource; doing: Doing; ground: boolean }) {
  const { items, ...rest } = props;
  return (
    <ul className="items-list">
      {items.map((item) => (
        <ItemRow key={item.id} item={item} {...rest} />
      ))}
    </ul>
  );
}

function Inventory(props: Omit<Props, 'kind' | 'myTurn'> & { doing: Doing }) {
  const { entity, view, doing } = props;
  const carried = carriedItems(entity, view);
  const ground = groundItems(entity, view);
  return (
    <>
      {carried.length === 0 ? (
        <p className="items-empty">Carrying nothing.</p>
      ) : (
        <ItemList items={carried} entity={entity} doing={doing} ground={false} />
      )}
      <h4>On the ground</h4>
      {ground.length === 0 ? (
        <p className="items-empty">Nothing within reach.</p>
      ) : (
        <ItemList items={ground} entity={entity} doing={doing} ground />
      )}
    </>
  );
}

function Equipment(props: Omit<Props, 'kind' | 'myTurn'> & { doing: Doing }) {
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
                {resourceName(item)}{' '}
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

/** What the entity carries and what lies within reach, or what it wears; the buttons post the item actions. */
export function ItemsPanel({ kind, entity, view, myTurn }: Props) {
  const actions = useActionPost(entity, myTurn);
  const owned = textList(entity, 'actions');
  const doing: Doing = {
    run: (type, item) => actions.post({ type, params: { item } }),
    can: (type) => actions.ready && (type === 'drink' || owned.includes(type)),
  };
  const title = kind === 'inventory' ? 'Inventory' : 'Equipment';
  const Body = kind === 'inventory' ? Inventory : Equipment;
  return (
    <section className="items-panel" aria-label={title}>
      <h3>{title}</h3>
      <Body entity={entity} view={view} doing={doing} />
      {actions.error && (
        <span className="form-error" role="alert">
          {resourceName(entity)}: {actions.error}
        </span>
      )}
    </section>
  );
}
