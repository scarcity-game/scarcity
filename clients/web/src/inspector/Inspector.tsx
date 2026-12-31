import { ThingActs } from '../game/control/ThingActs.tsx';
import { isRemembered, type Resource } from '../resources/cache.ts';
import { ChildList } from './ChildList.tsx';
import { CreatureSheet } from './CreatureSheet.tsx';
import { EntityPanel, FactList } from './EntityPanel.tsx';
import { itemFacts } from './itemFacts.ts';
import { onlyItem, resourceName } from '../resources/resourceName.ts';
import { StairsInspector } from './StairsInspector.tsx';

/** The resource whose children list holds `id`, if it is loaded. */
export function parentOf(
  id: string,
  resources: ReadonlyMap<string, Resource>,
): Resource | undefined {
  for (const resource of resources.values()) if (resource.children.includes(id)) return resource;
  return undefined;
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

export function isCreature({ entityKind }: Resource): boolean {
  return entityKind === 'player' || entityKind === 'mob' || entityKind === 'npc';
}

interface InspectorProps {
  shown: Resource;
  /** The game the area is in: where the stairs' link finds the area beyond. */
  gameId?: string;
  /** For a spectator: a player's map follows their own entity. */
  following?: FollowControl;
  /** The area's game time. */
  now?: number;
  /** What is shown is of now, so the server's sheets are too: not in a replay. */
  live?: boolean;
  /** The user's own entity. */
  own?: Resource;
  resources: ReadonlyMap<string, Resource>;
  onSelect: (id: string | null) => void;
  /** For an item the user's entity could put on or take off: the way to the Equipment window with it. */
  equipment?: { change: 'equip' | 'unequip'; open: () => void };
  isStale: (id: string) => boolean;
}

/**
 * The panel of the shown resource; stairs get the way to the area beyond too, and a creature in sight its sheet. One
 * out of sight has only what is remembered of it.
 */
function ShownPanel({ shown, gameId, resources, isStale, now, live, own }: InspectorProps) {
  const around = { stale: isStale(shown.id), resources, now };
  if (gameId !== undefined && isStairs(shown))
    return <StairsInspector stairs={shown} gameId={gameId} {...around} />;
  if (live && isCreature(shown) && !isRemembered(shown))
    return <CreatureSheet entity={shown} own={own} {...around} />;
  return <EntityPanel resource={shown} {...around} />;
}

/** Leads to where it is equipped or taken off, after a look at what would change. */
function EquipmentButton({
  name,
  change,
  open,
}: { name: string } & NonNullable<InspectorProps['equipment']>) {
  const words = change === 'equip' ? 'Equip…' : 'Unequip…';
  return (
    <button
      type="button"
      className="inspector-equipment"
      title="Opens Equipment, which shows what would change first"
      aria-label={`${words} ${name}`}
      onClick={open}
    >
      {words}
    </button>
  );
}

/** The numbers of the one item of a stash, in the stash's window: that goes by the item's name. */
function OnlyItemFacts({ shown, resources }: Pick<InspectorProps, 'shown' | 'resources'>) {
  const item = onlyItem(shown, resources);
  return item ? <FactList facts={itemFacts(item)} /> : null;
}

/** All there is to know of a resource, with a way up to its holder and down to what it holds. */
export function Inspector(props: InspectorProps) {
  const { shown, resources, onSelect, following, own } = props;
  const holder = parentOf(shown.id, resources);
  return (
    <div className="inspector">
      {holder?.resourceKind === 'entity' && (
        <button
          type="button"
          className="inspector-up"
          title="Shows what holds it. It doesn't move anything in the game."
          onClick={() => onSelect(holder.id)}
        >
          Show container: {resourceName(holder, resources)}
        </button>
      )}
      <ThingActs thing={shown} />
      {props.equipment && <EquipmentButton name={resourceName(shown)} {...props.equipment} />}
      <ShownPanel {...props} />
      <OnlyItemFacts {...{ shown, resources }} />
      {following && shown.resourceKind === 'entity' && (
        <FollowButton entity={shown} following={following} />
      )}
      <ChildList parent={shown} {...{ resources, own, onSelect }} />
    </div>
  );
}
