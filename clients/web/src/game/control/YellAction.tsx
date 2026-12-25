import type { Resource } from '../../resources/cache.ts';
import { ActionError } from './ActionError.tsx';
import { useActionKey } from './useActionKey.ts';
import { useActionPost } from './useActionPost.ts';

const KEY = 'y';

/** The action bar's `yell`, by its button or its key; not while the turns are taken (`held`). */
export function YellAction(props: { entity: Resource; myTurn: boolean; held: boolean }) {
  const { entity, myTurn, held } = props;
  const action = useActionPost(entity, myTurn && !held);
  function yell() {
    if (action.ready) action.post({ type: 'yell', params: {} });
  }
  useActionKey(KEY, yell);
  return (
    <div role="group" aria-label="Yell">
      <button
        type="button"
        disabled={!action.ready}
        aria-keyshortcuts={KEY}
        title="A loud noise: it wakes and draws those who hear it"
        onClick={yell}
      >
        Yell <kbd aria-hidden="true">{KEY.toUpperCase()}</kbd>
      </button>
      <ActionError entity={entity} error={action.error} />
    </div>
  );
}
