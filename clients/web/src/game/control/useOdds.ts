import { useEffect, useState } from 'react';
import { getOdds, type Odds } from '../../api/odds.ts';
import { useAuth } from '../../auth/AuthProvider.tsx';

/**
 * The odds at `path` (none for null), read again when `versions`, those of what they depend on, changes. The last
 * ones stay until the new ones come; null while there are none (a failed read is in the Client messages).
 */
export function useOdds<T extends Odds>(path: string | null, versions: string): T | null {
  const { authRequest } = useAuth();
  const [known, setKnown] = useState<{ path: string; odds: T } | null>(null);
  useEffect(() => {
    if (path === null) return;
    const reading = new AbortController();
    getOdds<T>(authRequest, path, reading.signal).then(
      (odds) => {
        if (!reading.signal.aborted) setKnown({ path, odds });
      },
      () => {
        if (!reading.signal.aborted) setKnown(null);
      },
    );
    return () => reading.abort();
  }, [authRequest, path, versions]);
  return known !== null && known.path === path ? known.odds : null;
}
