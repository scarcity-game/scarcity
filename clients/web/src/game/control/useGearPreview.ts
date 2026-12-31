import { useEffect, useState } from 'react';
import {
  getSheet,
  getSheetPreview,
  type CreatureSheet,
  type GearChange,
  type SheetPreview,
} from '../../api/sheet.ts';
import { useAuth } from '../../auth/AuthProvider.tsx';
import type { Resource } from '../../resources/cache.ts';

/** The sheet as it is and as it would be, read together; null for one that couldn't be had. */
export type GearPreview = { now: CreatureSheet; then: SheetPreview } | null;

/**
 * The preview of `change` for `entity`, read again when its version changes; the last one of the same change stays
 * until the new one comes. Undefined while there is none yet.
 */
export function useGearPreview(entity: Resource, change: GearChange): GearPreview | undefined {
  const { authRequest } = useAuth();
  const [known, setKnown] = useState<{ key: string; preview: GearPreview } | null>(null);
  const { id, version } = entity;
  const { type, item } = change;
  const key = `${id} ${type} ${item}`;
  useEffect(() => {
    const reading = new AbortController();
    function keep(preview: GearPreview) {
      if (!reading.signal.aborted) setKnown({ key, preview });
    }
    Promise.all([
      getSheet(authRequest, id, reading.signal),
      getSheetPreview(authRequest, id, { type, item }, reading.signal),
    ]).then(
      ([now, then]) => keep({ now, then }),
      () => keep(null),
    );
    return () => reading.abort();
  }, [authRequest, id, version, type, item, key]);
  return known?.key === key ? known.preview : undefined;
}
