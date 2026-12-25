import { useCallback, useRef, useState, type Dispatch, type SetStateAction } from 'react';
import { intentErrorMessage, postStep } from '../../api/intents.ts';
import { useAuth } from '../../auth/AuthProvider.tsx';
import type { Point } from '../../components/shapes.ts';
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
  post: (to: Point, onRefused?: () => void) => boolean;
}

function useErrorExpiry(error: string | null, setOutcome: Dispatch<SetStateAction<Outcome>>) {
  const clear = useCallback(() => setOutcome((was) => ({ ...was, error: null })), [setOutcome]);
  useClearAfter(error, clear);
}

/** Posting `step` for the entity, one at a time. */
export function useStepPost(entity: Resource | undefined): StepPost {
  const { authRequest } = useAuth();
  const [outcome, setOutcome] = useState<Outcome>({ busy: false, error: null, settled: 0 });
  // The same as `outcome`, at once: two keys can come before the next render.
  const gate = useRef({ busy: false, settled: 0 });
  const id = entity?.id;
  const version = entity?.version ?? 0;
  const post = useCallback(
    (to: Point, onRefused?: () => void) => {
      if (id === undefined || gate.current.busy || version < gate.current.settled) return false;
      gate.current.busy = true;
      setOutcome((was) => ({ ...was, busy: true, error: null }));
      postStep(authRequest, id, to, version).then(
        (result) => {
          gate.current = { busy: false, settled: result.version };
          setOutcome({ busy: false, error: null, settled: result.version });
        },
        (err: unknown) => {
          gate.current.busy = false;
          setOutcome((was) => ({ ...was, busy: false, error: intentErrorMessage(err) }));
          onRefused?.();
        },
      );
      return true;
    },
    [authRequest, id, version],
  );
  useErrorExpiry(outcome.error, setOutcome);
  const ready = !outcome.busy && version >= outcome.settled;
  return { error: outcome.error, ready, post };
}
