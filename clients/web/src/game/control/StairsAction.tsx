import { formatQuantity } from '../../format/units.ts';
import type { Resource } from '../../resources/cache.ts';
import { ActionError } from './ActionError.tsx';
import { STAIRS_REACH, stairsInReach } from './inReach.ts';
import { useActionPost } from './useActionPost.ts';

/** "Take the stairs down", or just "Take the stairs" with none to take. */
function labelOf(stairs: Resource | undefined): string {
  if (stairs === undefined) return 'Take the stairs';
  return stairs.prototype === 'stairs-up' ? 'Take the stairs up' : 'Take the stairs down';
}

/** The action bar's `traverse`: takes the stairs the entity stands by. */
export function StairsAction(props: {
  entity: Resource;
  myTurn: boolean;
  view: ReadonlyMap<string, Resource>;
}) {
  const { entity, myTurn, view } = props;
  const action = useActionPost(entity, myTurn);
  const stairs = stairsInReach(entity, view);
  const reach = formatQuantity(STAIRS_REACH, 'length');
  return (
    <div role="group" aria-label="Stairs">
      <button
        type="button"
        disabled={!action.ready || stairs === undefined}
        title={stairs ? undefined : `No stairs to take within ${reach}`}
        onClick={() => stairs && action.post({ type: 'traverse', params: { stairs: stairs.id } })}
      >
        {labelOf(stairs)}
      </button>
      <ActionError entity={entity} error={action.error} />
    </div>
  );
}
