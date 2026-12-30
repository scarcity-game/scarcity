import { useCallback, useEffect, useState } from 'react';
import { postRest, type RestResult } from '../../api/rest.ts';
import type { Resource } from '../../resources/cache.ts';
import { useClearAfter } from '../useWait.ts';
import type { ActionPost } from './useActionPost.ts';
import { whyRestOver } from './whyOver.ts';

/** Whether it rests to full, and the answer that ended the last time, for a while. */
interface Resting {
  full: boolean;
  over: RestResult | null;
}

/** What `answer` makes of `was`: null for a refusal, which is shown as the action's own error. */
function restedOn(was: Resting, answer: RestResult | null): Resting {
  return !was.full || answer?.more ? was : { full: false, over: answer };
}

export interface RestToFull {
  /** It rests to full now. */
  resting: boolean;
  /** Why the last one stopped, for a while. */
  stopped: string | null;
  set: (on: boolean) => void;
}

/**
 * Resting to full: asked for again for as long as the server says that there is more. A noise, a blow or a mob that
 * comes into sight ends it, by the server's rule.
 */
export function useRestToFull(
  { ready, send }: ActionPost,
  view: ReadonlyMap<string, Resource>,
): RestToFull {
  const [{ full, over }, setResting] = useState<Resting>({ full: false, over: null });
  const next = full && ready;
  useEffect(() => {
    if (next) send(postRest, (answer) => setResting((was) => restedOn(was, answer)));
  }, [next, send]);
  const forget = useCallback(() => setResting((was) => ({ ...was, over: null })), []);
  useClearAfter(over?.ended ?? null, forget);
  const set = useCallback((on: boolean) => setResting({ full: on, over: null }), []);
  return { resting: full, stopped: over && whyRestOver(over, view), set };
}
