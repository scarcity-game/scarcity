import { isRemembered, type Resource } from '../resources/cache.ts';
import { resourceName } from '../resources/resourceName.ts';
import { ItemIcon } from '../sprites/ItemPicture.tsx';
import { SpriteIcon } from '../sprites/Sprite.tsx';
import { itemLookOf, stashLookOf } from '../sprites/stashLook.ts';
import type { CellLookup } from './cellFacts.ts';
import { factsOf, type Fact, type Surroundings } from './facts.ts';

export function FactList({ facts }: { facts: readonly Fact[] }) {
  return (
    <dl className="entity-facts">
      {facts.map((fact) => (
        <div key={fact.label} className="entity-fact" data-fact={fact.label}>
          <dt>{fact.label}</dt>
          <dd title={fact.title}>{fact.value}</dd>
        </div>
      ))}
    </dl>
  );
}

/** An item as it looks, a stash as the map draws it, any other entity as its sprite; an area and a cell have none. */
function ResourceIcon({ resource, resources }: { resource: Resource; resources?: CellLookup }) {
  const item = itemLookOf(resource);
  if (item) return <ItemIcon item={item} />;
  const stash = stashLookOf(resource, resources);
  if (stash) return <ItemIcon {...stash} />;
  return resource.resourceKind === 'entity' ? <SpriteIcon entity={resource} /> : null;
}

interface EntityHeadProps {
  resource: Resource;
  resources?: CellLookup;
  stale?: boolean;
}

/** The resource's icon beside its name. */
export function EntityHead({ resource, resources, stale = false }: EntityHeadProps) {
  return (
    <div className="entity-panel-head">
      <ResourceIcon {...{ resource, resources }} />
      <h3 className="entity-panel-title">
        {resourceName(resource)}
        {stale && <em> (stale)</em>}
      </h3>
    </div>
  );
}

interface EntityPanelProps extends Surroundings {
  resource: Resource;
  /** Marks the values as possibly out of date (a fetch for them failed). */
  stale?: boolean;
  /** Only the rows a player looks for: the hover card, which can't be unfolded. */
  brief?: boolean;
}

/** An item carries no `remembered` of its own: it is remembered when its holder is. */
function shownFromMemory(resource: Resource, resources: CellLookup | undefined): boolean {
  if (isRemembered(resource)) return true;
  if (resource.resourceKind !== 'item') return false;
  return [...(resources?.values() ?? [])].some(
    (holder) => isRemembered(holder) && holder.children.includes(resource.id),
  );
}

/** A cell's facts are for inspecting it: hovered, it only says that it is floor. */
function shownFacts(resource: Resource, brief: boolean, around: Surroundings) {
  return brief && resource.resourceKind === 'cell'
    ? { main: [], more: [] }
    : factsOf(resource, around);
}

/**
 * The entity panel (#79): one component, used as the hover card and in the dock.
 * Every value is the server's; a missing one shows "—". The entity's icon (#208)
 * stands beside its name.
 */
export function EntityPanel(props: EntityPanelProps) {
  const { resource, stale = false, brief = false, ...around } = props;
  const { main, more } = shownFacts(resource, brief, around);
  return (
    <div className="entity-panel" data-resource-id={resource.id}>
      <EntityHead {...{ resource, stale }} resources={around.resources} />
      {shownFromMemory(resource, around.resources) && (
        <p className="entity-remembered">Last seen here; out of sight now</p>
      )}
      <FactList facts={main} />
      {!brief && more.length > 0 && (
        <details className="entity-details">
          <summary>More</summary>
          <FactList facts={more} />
        </details>
      )}
    </div>
  );
}
