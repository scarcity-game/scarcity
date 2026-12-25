import { isRemembered, type Resource } from '../resources/cache.ts';
import { CreatureSheet } from './CreatureSheet.tsx';
import { EntityPanel } from './EntityPanel.tsx';
import { nameOf } from './facts.ts';
import { StairsInspector } from './StairsInspector.tsx';

/** The resource whose children list holds `id`, if it is loaded. */
export function parentOf(
  id: string,
  resources: ReadonlyMap<string, Resource>,
): Resource | undefined {
  for (const resource of resources.values()) if (resource.children.includes(id)) return resource;
  return undefined;
}

function ChildList({
  parent,
  resources,
  onSelect,
}: {
  parent: Resource;
  resources: ReadonlyMap<string, Resource>;
  onSelect: (id: string) => void;
}) {
  // An area's cells are its floor plan, not something in it: they are picked on the map.
  // One the client hasn't loaded has no name to show yet.
  const children = parent.children
    .map((id) => resources.get(id))
    .filter((child): child is Resource => child !== undefined && child.resourceKind !== 'cell');
  if (children.length === 0) return null;
  return (
    <ul className="inspector-children" aria-label={`In ${nameOf(parent)}`}>
      {children.map((child) => (
        <li key={child.id} data-resource-id={child.id}>
          <button type="button" onClick={() => onSelect(child.id)}>
            {nameOf(child)}
          </button>
        </li>
      ))}
    </ul>
  );
}

function UpLink({
  parent,
  onSelect,
}: {
  parent: Resource | undefined;
  onSelect: (id: string | null) => void;
}) {
  if (!parent) return null;
  const isArea = parent.resourceKind === 'area';
  const label = isArea ? `Show area: ${nameOf(parent)}` : `Show container: ${nameOf(parent)}`;
  return (
    <button
      type="button"
      className="inspector-up"
      title="Shows this resource's parent here. It doesn't move anything in the game."
      onClick={() => onSelect(isArea ? null : parent.id)}
    >
      {label}
    </button>
  );
}

/** What the spectator follows, and how to change it. */
export interface FollowControl {
  followedId: string | null;
  follow: (id: string) => void;
  stop: () => void;
}

/** Follow or stop following the shown entity: the map keeps it centred, and a change of area goes with it. */
function FollowButton({ entity, following }: { entity: Resource; following: FollowControl }) {
  const on = following.followedId === entity.id;
  // Where a remembered entity is now is unknown: nothing to start following.
  if (!on && isRemembered(entity)) return null;
  return (
    <button
      type="button"
      className="inspector-follow"
      aria-pressed={on}
      onClick={() => (on ? following.stop() : following.follow(entity.id))}
    >
      {on ? 'Stop following' : 'Follow'}
    </button>
  );
}

function isStairs(resource: Resource): boolean {
  return (
    resource.resourceKind === 'entity' && /^stairs-(up|down)$/.test(String(resource.prototype))
  );
}

function isCreature({ entityKind }: Resource): boolean {
  return entityKind === 'player' || entityKind === 'mob' || entityKind === 'npc';
}

interface InspectorProps {
  /** The game the area is in: where the stairs' link finds the level beyond. */
  gameId?: string;
  /** For a spectator: a player's map follows their own entity. */
  following?: FollowControl;
  /** The area's game time. */
  now?: number;
  /** What is shown is of now, so the server's sheets are too: not in a replay. */
  live?: boolean;
  /** The user's own entity. */
  own?: Resource;
  /** The selected resource; null or not loaded shows `area`. */
  selected: Resource | undefined;
  area: Resource | undefined;
  resources: ReadonlyMap<string, Resource>;
  onSelect: (id: string | null) => void;
  isStale: (id: string) => boolean;
}

/**
 * The panel of the shown resource; stairs get the way to the level beyond too, and a creature in sight its sheet. One
 * out of sight has only what is remembered of it.
 */
function ShownPanel({
  shown,
  gameId,
  resources,
  isStale,
  now,
  live,
  own,
}: InspectorProps & { shown: Resource }) {
  const around = { stale: isStale(shown.id), resources, now };
  if (gameId !== undefined && isStairs(shown))
    return <StairsInspector stairs={shown} gameId={gameId} {...around} />;
  if (live && isCreature(shown) && !isRemembered(shown))
    return <CreatureSheet entity={shown} own={own} {...around} />;
  return <EntityPanel resource={shown} {...around} />;
}

/**
 * The docked panel (#79, docked by #80): the selected resource in the entity
 * panel, with a way up to its parent and down to its children. With nothing
 * selected it shows the area and its entities.
 */
export function Inspector(props: InspectorProps) {
  const { selected, area, resources, onSelect, following } = props;
  const shown = selected ?? area;
  return (
    <aside className="area-panel inspector" aria-label="Inspector">
      <h2>Inspector</h2>
      {selected && <UpLink parent={parentOf(selected.id, resources)} onSelect={onSelect} />}
      {shown ? (
        <>
          <ShownPanel {...props} shown={shown} />
          {following && shown.resourceKind === 'entity' && (
            <FollowButton entity={shown} following={following} />
          )}
          <ChildList parent={shown} resources={resources} onSelect={onSelect} />
        </>
      ) : (
        <p>Loading…</p>
      )}
    </aside>
  );
}
