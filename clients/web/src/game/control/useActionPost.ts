import { useCallback, useState } from 'react';
import {
  type ActionSpec,
  type IntentResult,
  intentErrorMessage,
  postAction,
} from '../../api/intents.ts';
import { useAuth } from '../../auth/AuthProvider.tsx';
import type { Resource } from '../../resources/cache.ts';
import type { Request } from '../../resources/worldApi.ts';
import { useClearAfter } from '../useWait.ts';

export interface ActionPost {
  /** The buttons are usable: it is the entity's turn, no post is in flight, the view is up to date. */
  ready: boolean;
  error: string | null;
  /** Posts the action for the entity, on the version the view holds. */
  post: (actionSpec: ActionSpec) => void;
  /** The same for what else advances the entity as an intent does; tells `answered` the answer, null for a refusal. */
  send: <T extends IntentResult>(ask: Ask<T>, answered?: (result: T | null) => void) => void;
}

/** Asks something of the server for the `entity`, chosen on `ifVersion` of it. */
type Ask<T> = (request: Request, entity: string, ifVersion: number) => Promise<T>;

interface Outcome {
  busy: boolean;
  error: string | null;
  /** The entity version the last accepted advance left it at; the view must hold it before the next post. */
  settled: number;
}

/** Sending something for the entity on `version` of it, and what became of the last. */
function useSend(id: string, version: number) {
  const { authRequest } = useAuth();
  const [outcome, setOutcome] = useState<Outcome>({ busy: false, error: null, settled: 0 });
  const send = useCallback(
    <T extends IntentResult>(ask: Ask<T>, answered?: (result: T | null) => void) => {
      setOutcome((previous) => ({ ...previous, busy: true, error: null }));
      ask(authRequest, id, version).then(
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
  return { outcome, send };
}

/** Told of each action posted for `entity`; what it returns is told the answer, null for a refusal. */
export type OnPosted = (
  actionSpec: ActionSpec,
  entity: string,
) => ((result: IntentResult | null) => void) | undefined;

/** Posting actions for `entity`, one at a time, only on its turn; with none, never ready. */
export function useActionPost(
  entity: Resource | undefined,
  myTurn: boolean,
  onPosted?: OnPosted,
): ActionPost {
  const { id = '', version = 0 } = entity ?? {};
  const { outcome, send } = useSend(id, version);
  const post = useCallback(
    (actionSpec: ActionSpec) =>
      send(
        (request, entityId, ifVersion) => postAction(request, entityId, actionSpec, ifVersion),
        onPosted?.(actionSpec, id),
      ),
    [send, onPosted, id],
  );
  const ready = myTurn && !outcome.busy && version >= outcome.settled;
  return { ready, error: outcome.error, post, send };
}
