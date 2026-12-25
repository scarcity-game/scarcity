import { useEffect, useState } from 'react';
import { getStrikeOdds, type StrikeOdds } from '../../api/odds.ts';
import { useAuth } from '../../auth/AuthProvider.tsx';
import type { Resource } from '../../resources/cache.ts';

interface Known {
  striker: string;
  target: string;
  odds: StrikeOdds;
}

/**
 * The odds of `striker` striking `target`, while they are `wanted`, read again when either changes. The last ones stay until the
 * new ones come; null while there are none (a failed read is in the Client messages).
 */
export function useStrikeOdds(
  striker: Resource,
  target: Resource | undefined,
  wanted: boolean,
): StrikeOdds | null {
  const { authRequest } = useAuth();
  const [known, setKnown] = useState<Known | null>(null);
  const strikerId = striker.id;
  const targetId = target?.id;
  const versions = `${striker.version} ${target?.version}`;
  useEffect(() => {
    if (!wanted || targetId === undefined) return;
    const reading = new AbortController();
    getStrikeOdds(authRequest, strikerId, targetId, reading.signal).then(
      (odds) => {
        if (!reading.signal.aborted) setKnown({ striker: strikerId, target: targetId, odds });
      },
      () => {
        if (!reading.signal.aborted) setKnown(null);
      },
    );
    return () => reading.abort();
  }, [authRequest, strikerId, targetId, versions, wanted]);
  return known?.striker === strikerId && known.target === targetId ? known.odds : null;
}
