import { isRemembered, type Resource } from '../resources/cache.ts';
import { SpriteIcon } from '../sprites/Sprite.tsx';
import type { CellLookup } from './cellFacts.ts';
import { factsOf, nameOf, type Fact } from './facts.ts';

function FactList({ facts }: { facts: readonly Fact[] }) {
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

/** Id, version and children: there, but folded away. */
function ResourceDetails({ resource }: { resource: Resource }) {
  return (
    <details className="entity-details">
      <summary>id, version, children</summary>
      <dl className="entity-facts">
        <div className="entity-fact" data-fact="id">
          <dt>id</dt>
          <dd>
            <code>{resource.id}</code>
          </dd>
        </div>
        <div className="entity-fact" data-fact="version">
          <dt>version</dt>
          <dd className="resource-version">{resource.version}</dd>
        </div>
        <div className="entity-fact" data-fact="children">
          <dt>children</dt>
          <dd>{resource.children.length === 0 ? 'none' : resource.children.join(', ')}</dd>
        </div>
      </dl>
    </details>
  );
}

interface EntityPanelProps {
  resource: Resource;
  /** Marks the values as possibly out of date (a fetch for them failed). */
  stale?: boolean;
  /** The area's resources, to look a wall's cell and a cell's neighbours up in. */
  resources?: CellLookup;
  /** For stairs: the name of the level they lead to. */
  leadsTo?: string;
}

/** An item carries no `remembered` of its own: it is remembered when its holder is. */
function shownFromMemory(resource: Resource, resources: CellLookup | undefined): boolean {
  if (isRemembered(resource)) return true;
  if (resource.resourceKind !== 'item') return false;
  return [...(resources?.values() ?? [])].some(
    (holder) => isRemembered(holder) && holder.children.includes(resource.id),
  );
}

/**
 * The entity panel (#79): one component, used as the hover card and in the dock.
 * Every value is the server's; a missing one shows "—". The entity's icon (#208)
 * stands beside its name.
 */
export function EntityPanel({ resource, stale = false, resources, leadsTo }: EntityPanelProps) {
  return (
    <div className="entity-panel" data-resource-id={resource.id}>
      <div className="entity-panel-head">
        {resource.resourceKind === 'entity' && <SpriteIcon entity={resource} />}
        <h3 className="entity-panel-title">
          {nameOf(resource)}
          {stale && <em> (stale)</em>}
        </h3>
      </div>
      {shownFromMemory(resource, resources) && (
        <p className="entity-remembered">Last seen here; out of sight now</p>
      )}
      <FactList facts={factsOf(resource, resources, leadsTo)} />
      <ResourceDetails resource={resource} />
    </div>
  );
}
