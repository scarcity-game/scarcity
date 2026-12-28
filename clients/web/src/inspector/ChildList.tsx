import { formatQuantity } from '../format/units.ts';
import { PREFS } from '../prefs/catalogue.ts';
import { usePreference } from '../prefs/store.ts';
import type { Resource } from '../resources/cache.ts';
import { CHILD_ORDERS, isWall, metresBetween, ordered, type ChildOrder } from './childOrder.ts';
import { nameOf } from './facts.ts';

type Loaded = ReadonlyMap<string, Resource>;

/** How many things in a stash its row names before it only counts them. */
const NAMED = 3;

/**
 * The loaded children of `parent`. An area's cells are its floor plan, not something in it: they are picked on the
 * map. One the client hasn't loaded has no name to show yet.
 */
function childrenOf(parent: Resource, resources: Loaded): Resource[] {
  return parent.children
    .map((id) => resources.get(id))
    .filter((child): child is Resource => child !== undefined && child.resourceKind !== 'cell');
}

/** What lies in a stash: "dagger, cloak, pebble and 2 more"; empty for anything else. */
function contentsOf(child: Resource, resources: Loaded): string {
  if (child.prototype !== 'stash') return '';
  const names = childrenOf(child, resources).map((item) => nameOf(item));
  const more = names.length - NAMED;
  return more > 0 ? `${names.slice(0, NAMED).join(', ')} and ${more} more` : names.join(', ');
}

interface RowsProps {
  rows: readonly Resource[];
  resources: Loaded;
  /** Whom the distances are from; absent: none are shown. */
  from?: Resource;
  onSelect: (id: string) => void;
}

function Rows({ rows, resources, from, onSelect }: RowsProps) {
  return rows.map((child) => {
    const metres = from && from.id !== child.id ? metresBetween(from, child) : null;
    const notes = [
      contentsOf(child, resources),
      metres === null ? '' : formatQuantity(metres, 'length'),
    ].filter((note) => note !== '');
    return (
      <li key={child.id} data-resource-id={child.id}>
        <button type="button" onClick={() => onSelect(child.id)}>
          {nameOf(child)}
        </button>
        {notes.length > 0 && <span className="inspector-child-notes">{notes.join(' · ')}</span>}
      </li>
    );
  });
}

function OrderControl({ measured }: { measured: boolean }) {
  const [order, setOrder] = usePreference(PREFS.childOrder);
  const orders = CHILD_ORDERS.filter(({ value }) => measured || value !== 'nearest');
  const shown = orders.some(({ value }) => value === order) ? order : 'kind';
  return (
    <label className="inspector-order">
      Sort by{' '}
      <select value={shown} onChange={(event) => setOrder(event.target.value as ChildOrder)}>
        {orders.map(({ value, label }) => (
          <option key={value} value={value}>
            {label}
          </option>
        ))}
      </select>
    </label>
  );
}

interface ChildListProps {
  parent: Resource;
  resources: Loaded;
  /** The user's own entity: what is nearest is nearest to it. */
  own?: Resource;
  onSelect: (id: string) => void;
}

/** What is in the shown resource. */
export function ChildList(props: ChildListProps) {
  const { parent, resources, onSelect } = props;
  const children = childrenOf(parent, resources);
  if (children.length === 0) return null;
  if (parent.resourceKind === 'area') return <AreaList {...props}>{children}</AreaList>;
  return (
    <ul className="inspector-children" aria-label={`In ${nameOf(parent)}`}>
      <Rows rows={children} {...{ resources, onSelect }} />
    </ul>
  );
}

/** What is in an area, sorted as the user likes, its many walls folded away at the end. */
function AreaList(props: ChildListProps & { children: Resource[] }) {
  const { parent, resources, own, onSelect, children } = props;
  const [order] = usePreference(PREFS.childOrder);
  const sorted = ordered(children, order, own);
  const walls = sorted.filter((child) => isWall(child));
  const rest = { resources, onSelect, from: order === 'nearest' ? own : undefined };
  return (
    <>
      <OrderControl measured={own !== undefined} />
      <ul className="inspector-children" aria-label={`In ${nameOf(parent)}`}>
        <Rows rows={sorted.filter((child) => !isWall(child))} {...rest} />
      </ul>
      {walls.length > 0 && (
        <details className="inspector-walls">
          <summary>{walls.length === 1 ? '1 wall' : `${walls.length} walls`}</summary>
          <ul className="inspector-children" aria-label={`Walls of ${nameOf(parent)}`}>
            <Rows rows={walls} {...rest} />
          </ul>
        </details>
      )}
    </>
  );
}
