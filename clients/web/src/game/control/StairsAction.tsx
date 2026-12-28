import type { Resource } from '../../resources/cache.ts';
import { ActionError } from './ActionError.tsx';
import { stairsInReach } from './inReach.ts';
import { useActionPost } from './useActionPost.ts';

function labelOf(stairs: Resource): string {
  const way = stairs.prototype === 'stairs-up' ? 'Take the stairs up' : 'Take the stairs down';
  return typeof stairs.leadsTo === 'string' ? `${way} to ${stairs.leadsTo}` : way;
}

/** The action bar's `traverse`: takes the stairs the entity stands by; no button away from any. */
export function StairsAction(props: {
  entity: Resource;
  myTurn: boolean;
  view: ReadonlyMap<string, Resource>;
}) {
  const { entity, myTurn, view } = props;
  const action = useActionPost(entity, myTurn);
  const stairs = stairsInReach(entity, view);
  if (stairs === undefined) return <ActionError entity={entity} error={action.error} />;
  return (
    <div role="group" aria-label="Stairs">
      <button
        type="button"
        disabled={!action.ready}
        onClick={() => action.post({ type: 'traverse', params: { stairs: stairs.id } })}
      >
        {labelOf(stairs)}
      </button>
      <ActionError entity={entity} error={action.error} />
    </div>
  );
}
