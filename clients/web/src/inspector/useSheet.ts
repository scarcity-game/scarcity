import { useEffect, useState } from 'react';
import { getSheet, type CreatureSheet } from '../api/sheet.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import type { Resource } from '../resources/cache.ts';

/**
 * The sheet of `entity`, read again when its version changes. The last one stays until the new one comes; null while
 * there is none (a failed read is in the Client messages).
 */
export function useSheet(entity: Resource): CreatureSheet | null {
  const { authRequest } = useAuth();
  const [known, setKnown] = useState<{ id: string; sheet: CreatureSheet } | null>(null);
  const { id, version } = entity;
  useEffect(() => {
    const reading = new AbortController();
    getSheet(authRequest, id, reading.signal).then(
      (sheet) => {
        if (!reading.signal.aborted) setKnown({ id, sheet });
      },
      () => {
        if (!reading.signal.aborted) setKnown(null);
      },
    );
    return () => reading.abort();
  }, [authRequest, id, version]);
  return known?.id === id ? known.sheet : null;
}
