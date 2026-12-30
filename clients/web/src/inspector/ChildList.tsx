import { exactQuantity, formatRoughQuantity } from '../format/units.ts';
import { PREFS } from '../prefs/catalogue.ts';
import { usePreference } from '../prefs/store.ts';
import { isRemembered, type Resource } from '../resources/cache.ts';
import { levelText } from '../resources/creatureLevel.ts';
import { ThingActs } from '../game/control/ThingActs.tsx';
import { ThreatGradeText } from '../game/ThreatText.tsx';
import {
  CHILD_ORDERS,
  isFixture,
  isWall,
  metresBetween,
  ordered,
  type ChildOrder,
} from './childOrder.ts';
import { resourceName } from '../resources/resourceName.ts';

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

/** What lies in a stash: "dagger, cloak, pebble and 2 more"; empty for anything else, and for one named after its item. */
function contentsOf(child: Resource, resources: Loaded): string {
  if (child.prototype !== 'stash' || child.children.length === 1) return '';
  const names = childrenOf(child, resources).map((item) => resourceName(item));
  const more = names.length - NAMED;
  return more > 0 ? `${names.slice(0, NAMED).join(', ')} and ${more} more` : names.join(', ');
}

interface RowsProps {
  rows: readonly Resource[];
  resources: Loaded;
  /** Whom the distances are from; absent: none are shown. */
  from?: Resource;
  selectedId?: string | null;
  onSelect: (id: string) => void;
}

function Row({
  child,
  resources,
  from,
  selectedId,
  onSelect,
}: Omit<RowsProps, 'rows'> & { child: Resource }) {
  const metres = from && from.id !== child.id ? metresBetween(from, child) : null;
  const notes = [contentsOf(child, resources), levelText(child)].filter((note) => note !== '');
  return (
    <li data-resource-id={child.id} data-selected={child.id === selectedId || undefined}>
      <button type="button" onClick={() => onSelect(child.id)}>
        {resourceName(child, resources)}
      </button>
      {notes.length > 0 && <span className="inspector-child-notes">{notes.join(' · ')}</span>}
      <ThreatGradeText id={child.id} />
      {child.resourceKind === 'item' && <ThingActs thing={child} />}
      {metres !== null && (
        <span className="inspector-child-metres" title={exactQuantity(metres, 'length')}>
          {formatRoughQuantity(metres, 'length')}
        </span>
      )}
    </li>
  );
}

function Rows({ rows, ...props }: RowsProps) {
  return rows.map((child) => <Row key={child.id} child={child} {...props} />);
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

/** Whether to list only what the user's entity sees now, not what it remembers. */
function SightControl() {
  const [inSight, setInSight] = usePreference(PREFS.childrenInSight);
  return (
    <label className="inspector-order">
      <input
        type="checkbox"
        checked={inSight}
        onChange={(event) => setInSight(event.target.checked)}
      />{' '}
      In sight only
    </label>
  );
}

interface ChildListProps {
  parent: Resource;
  resources: Loaded;
  /** The user's own entity: what is nearest is nearest to it. */
  own?: Resource;
  selectedId?: string | null;
  onSelect: (id: string) => void;
}

/** What is in the shown resource. */
export function ChildList(props: ChildListProps) {
  const { parent, resources, onSelect } = props;
  const children = childrenOf(parent, resources);
  if (children.length === 0) return null;
  if (parent.resourceKind === 'area') return <AreaList {...props}>{children}</AreaList>;
  return (
    <ul className="inspector-children" aria-label={`In ${resourceName(parent)}`}>
      <Rows rows={children} {...{ resources, onSelect }} />
    </ul>
  );
}

/** "112 walls, 9 fixtures", without the ones there are none of. */
function countOf(fixtures: readonly Resource[]): string {
  const walls = fixtures.filter((each) => isWall(each)).length;
  const others = fixtures.length - walls;
  return [
    walls === 0 ? '' : `${walls} ${walls === 1 ? 'wall' : 'walls'}`,
    others === 0 ? '' : `${others} ${others === 1 ? 'fixture' : 'fixtures'}`,
  ]
    .filter((count) => count !== '')
    .join(', ');
}

/** What is in an area, sorted as the user likes, its walls and other fixtures folded away at the end. */
function AreaList(props: ChildListProps & { children: Resource[] }) {
  const { parent, resources, own, selectedId, onSelect, children } = props;
  const [order] = usePreference(PREFS.childOrder);
  const [inSight] = usePreference(PREFS.childrenInSight);
  // A spectator sees everything: there is nothing to leave out, nor a way to say so.
  const others = children.filter((child) => child.id !== own?.id);
  const shown = own && inSight ? others.filter((child) => !isRemembered(child)) : others;
  const sorted = ordered(shown, order, own, resources);
  const fixtures = sorted.filter((child) => isFixture(child));
  const rest = { resources, selectedId, onSelect, from: own };
  return (
    <>
      <div className="inspector-orders">
        <OrderControl measured={own !== undefined} />
        {own && <SightControl />}
      </div>
      <ul className="inspector-children" aria-label={`In ${resourceName(parent)}`}>
        <Rows rows={sorted.filter((child) => !isFixture(child))} {...rest} />
      </ul>
      {fixtures.length > 0 && (
        <details className="inspector-fixtures">
          <summary>{countOf(fixtures)}</summary>
          <ul className="inspector-children" aria-label={`Fixtures of ${resourceName(parent)}`}>
            <Rows rows={fixtures} {...rest} />
          </ul>
        </details>
      )}
    </>
  );
}
