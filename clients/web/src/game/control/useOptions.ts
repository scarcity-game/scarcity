import { useEffect, useState } from 'react';
import { getOptions, type Option } from '../../api/options.ts';
import { useAuth } from '../../auth/AuthProvider.tsx';
import type { Resource } from '../../resources/cache.ts';

const NONE: readonly Option[] = [];

/**
 * What the user's entity could do now, read again whenever it changes or game time passes. The last ones stay until
 * the new ones come; none while there are none to be had (a failed read is in the Client messages).
 */
export function useOptions(
  entity: Resource | undefined,
  now: number | undefined,
): readonly Option[] {
  const { authRequest } = useAuth();
  const [known, setKnown] = useState<{ id: string; options: readonly Option[] } | null>(null);
  const { id, version } = entity ?? {};
  useEffect(() => {
    if (id === undefined) return;
    const reading = new AbortController();
    getOptions(authRequest, id, reading.signal).then(
      (options) => {
        if (!reading.signal.aborted) setKnown({ id, options });
      },
      () => {
        if (!reading.signal.aborted) setKnown(null);
      },
    );
    return () => reading.abort();
  }, [authRequest, id, version, now]);
  return known !== null && known.id === id ? known.options : NONE;
}
