import type { Option } from '../../api/options.ts';
import type { Resource } from '../../resources/cache.ts';
import { ActionError } from './ActionError.tsx';
import { choicesOf, startable } from './choices.ts';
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
  options: readonly Option[];
}) {
  const { entity, myTurn, view, options } = props;
  const action = useActionPost(entity, myTurn);
  const nearest = startable(choicesOf(options, 'traverse', 'stairs', view))[0];
  if (nearest === undefined) return <ActionError entity={entity} error={action.error} />;
  const { type, params } = nearest.option;
  return (
    <div role="group" aria-label="Stairs">
      <button type="button" disabled={!action.ready} onClick={() => action.post({ type, params })}>
        {labelOf(nearest.aim)}
      </button>
      <ActionError entity={entity} error={action.error} />
    </div>
  );
}
