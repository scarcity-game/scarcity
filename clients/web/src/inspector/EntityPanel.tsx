import { isRemembered, type Resource } from '../resources/cache.ts';
import { ThreatLine } from '../game/ThreatText.tsx';
import { nameWithLevel } from '../resources/creatureLevel.ts';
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
export function ResourceIcon(props: { resource: Resource; resources?: CellLookup; size?: number }) {
  const { resource, resources, size } = props;
  const item = itemLookOf(resource);
  if (item) return <ItemIcon item={item} size={size} />;
  const stash = stashLookOf(resource, resources);
  if (stash) return <ItemIcon {...stash} size={size} />;
  return resource.resourceKind === 'entity' ? <SpriteIcon entity={resource} size={size} /> : null;
}

/** The resource's icon beside its name. */
function EntityHead({ resource, resources }: { resource: Resource; resources?: CellLookup }) {
  return (
    <div className="entity-panel-head">
      <ResourceIcon {...{ resource, resources }} />
      <h3 className="entity-panel-title">{nameWithLevel(resource, resources)}</h3>
    </div>
  );
}

/** Says that the values may be out of date: a fetch for them failed. */
export function StaleNote({ stale }: { stale?: boolean }) {
  return stale ? <p className="entity-remembered">These values may be out of date</p> : null;
}

interface EntityPanelProps extends Surroundings {
  resource: Resource;
  /** Marks the values as possibly out of date (a fetch for them failed). */
  stale?: boolean;
  /** The hover card, which has no title and can't be unfolded: its name, and only the rows a player looks for. */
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
  if (brief && resource.resourceKind === 'cell') return { main: [], more: [] };
  const { main, more } = factsOf(resource, around);
  // The card's title has the level.
  return { main: brief ? main.filter(({ label }) => label !== 'level') : main, more };
}

/**
 * The entity panel (#79): one component, used as the hover card and in the windows.
 * Every value is the server's; a missing one shows "—".
 */
export function EntityPanel(props: EntityPanelProps) {
  const { resource, stale = false, brief = false, ...around } = props;
  const { main, more } = shownFacts(resource, brief, around);
  return (
    <div className="entity-panel" data-resource-id={resource.id}>
      {brief && <EntityHead resource={resource} resources={around.resources} />}
      {brief && <ThreatLine id={resource.id} />}
      <StaleNote stale={stale} />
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
