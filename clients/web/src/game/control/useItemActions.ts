import { useCallback, useState } from 'react';
import { type ItemActionType, intentErrorMessage, postItemAction } from '../../api/intents.ts';
import { useAuth } from '../../auth/AuthProvider.tsx';
import type { Resource } from '../../resources/cache.ts';
import { useClearAfter } from '../useWait.ts';

export interface ItemActions {
  /** The buttons are usable: it is the entity's turn, no post is in flight, the view is up to date. */
  ready: boolean;
  error: string | null;
  /** Posts the action on `item` for the entity, on the version the view holds. */
  post: (type: ItemActionType, item: string) => void;
}

interface Outcome {
  busy: boolean;
  error: string | null;
  /** The entity version the last accepted advance left it at; the view must hold it before the next post. */
  settled: number;
}

/** Posting `pick-up`, `drop`, `equip` and `unequip` for `entity`, one at a time, only on its turn. */
export function useItemActions(entity: Resource, myTurn: boolean): ItemActions {
  const { authRequest } = useAuth();
  const [outcome, setOutcome] = useState<Outcome>({ busy: false, error: null, settled: 0 });
  const { id, version } = entity;
  const post = useCallback(
    (type: ItemActionType, item: string) => {
      setOutcome((previous) => ({ ...previous, busy: true, error: null }));
      postItemAction(authRequest, id, { type, item }, version).then(
        (result) => setOutcome({ busy: false, error: null, settled: result.version }),
        (err: unknown) =>
          setOutcome((previous) => ({ ...previous, busy: false, error: intentErrorMessage(err) })),
      );
    },
    [authRequest, id, version],
  );
  const clearError = useCallback(
    () => setOutcome((previous) => ({ ...previous, error: null })),
    [],
  );
  useClearAfter(outcome.error, clearError);
  const ready = myTurn && !outcome.busy && version >= outcome.settled;
  return { ready, error: outcome.error, post };
}
