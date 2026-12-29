import { useCallback, useState } from 'react';
import {
  type ActionSpec,
  type IntentResult,
  intentErrorMessage,
  postAction,
} from '../../api/intents.ts';
import { useAuth } from '../../auth/AuthProvider.tsx';
import type { Resource } from '../../resources/cache.ts';
import { useClearAfter } from '../useWait.ts';

export interface ActionPost {
  /** The buttons are usable: it is the entity's turn, no post is in flight, the view is up to date. */
  ready: boolean;
  error: string | null;
  /** Posts the action for the entity, on the version the view holds; tells `answered` the answer, null for a refusal. */
  post: (actionSpec: ActionSpec, answered?: (result: IntentResult | null) => void) => void;
}

interface Outcome {
  busy: boolean;
  error: string | null;
  /** The entity version the last accepted advance left it at; the view must hold it before the next post. */
  settled: number;
}

/** Posting actions for `entity`, one at a time, only on its turn. */
export function useActionPost(entity: Resource, myTurn: boolean): ActionPost {
  const { authRequest } = useAuth();
  const [outcome, setOutcome] = useState<Outcome>({ busy: false, error: null, settled: 0 });
  const { id, version } = entity;
  const post = useCallback(
    (actionSpec: ActionSpec, answered?: (result: IntentResult | null) => void) => {
      setOutcome((previous) => ({ ...previous, busy: true, error: null }));
      postAction(authRequest, id, actionSpec, version).then(
        (result) => {
          setOutcome({ busy: false, error: null, settled: result.version });
          answered?.(result);
        },
        (err: unknown) => {
          setOutcome((previous) => ({ ...previous, busy: false, error: intentErrorMessage(err) }));
          answered?.(null);
        },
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
