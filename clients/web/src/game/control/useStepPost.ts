import { useCallback, useRef, useState, type Dispatch, type SetStateAction } from 'react';
import { intentErrorMessage, postStep, type IntentResult } from '../../api/intents.ts';
import { postGo, type Destination, type GoResult } from '../../api/way.ts';
import { useAuth } from '../../auth/AuthProvider.tsx';
import type { Point } from '../../resources/fields.ts';
import type { Resource } from '../../resources/cache.ts';
import { useClearAfter } from '../useWait.ts';

interface Outcome {
  busy: boolean;
  error: string | null;
  /** The entity version the last accepted step left it at; the next waits for the view to hold it. */
  settled: number;
}

export interface StepPost {
  error: string | null;
  /** No step is in flight, and the view has caught up with the last one. */
  ready: boolean;
  /** Posts a step on the version the view holds; false, and nothing posted, while the last one isn't settled. */
  post: (to: Point) => boolean;
  /** The same for a step of a walk, which the server picks; tells `answered` the answer, null for a refusal. */
  go: (destination: Destination, answered: (answer: GoResult | null) => void) => boolean;
}

function useErrorExpiry(error: string | null, setOutcome: Dispatch<SetStateAction<Outcome>>) {
  const clear = useCallback(() => setOutcome((was) => ({ ...was, error: null })), [setOutcome]);
  useClearAfter(error, clear);
}

/** Sending something for the entity on the version the view holds, one at a time. */
function useSend(id: string | undefined, version: number) {
  const [outcome, setOutcome] = useState<Outcome>({ busy: false, error: null, settled: 0 });
  // The same as `outcome`, at once: two keys can come before the next render.
  const gate = useRef({ busy: false, settled: 0 });
  function send<T extends IntentResult>(
    ask: (entityId: string) => Promise<T>,
    answered?: (answer: T | null) => void,
  ): boolean {
    if (id === undefined || gate.current.busy || version < gate.current.settled) return false;
    gate.current.busy = true;
    setOutcome((was) => ({ ...was, busy: true, error: null }));
    ask(id).then(
      (result) => {
        gate.current = { busy: false, settled: result.version };
        setOutcome({ busy: false, error: null, settled: result.version });
        answered?.(result);
      },
      (err: unknown) => {
        gate.current.busy = false;
        setOutcome((was) => ({ ...was, busy: false, error: intentErrorMessage(err) }));
        answered?.(null);
      },
    );
    return true;
  }
  return { outcome, setOutcome, send };
}

/** Moving the entity, one step at a time. */
export function useStepPost(entity: Resource | undefined): StepPost {
  const { authRequest } = useAuth();
  const version = entity?.version ?? 0;
  const { outcome, setOutcome, send } = useSend(entity?.id, version);
  useErrorExpiry(outcome.error, setOutcome);
  return {
    error: outcome.error,
    ready: !outcome.busy && version >= outcome.settled,
    post: (to) => send((id) => postStep(authRequest, id, to, version)),
    go: (destination, answered) =>
      send((id) => postGo(authRequest, id, destination, version), answered),
  };
}
