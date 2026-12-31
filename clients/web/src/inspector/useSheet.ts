import { useEffect, useState } from 'react';
import { getSheet, type CreatureSheet } from '../api/sheet.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import type { Request } from '../resources/worldApi.ts';
import type { Resource } from '../resources/cache.ts';

/** The last reading of each entity, by who reads: several windows show parts of the same sheet. */
const READINGS = new WeakMap<
  Request,
  Map<string, { version: number; sheet: Promise<CreatureSheet> }>
>();

/** One request for each version of an entity, however many ask. */
function readOnce(request: Request, { id, version }: Pick<Resource, 'id' | 'version'>) {
  const readings = READINGS.get(request) ?? new Map<string, never>();
  READINGS.set(request, readings);
  const last = readings.get(id);
  if (last?.version === version) return last.sheet;
  const sheet = getSheet(request, id);
  readings.set(id, { version, sheet });
  return sheet;
}

/**
 * The sheet of `entity`, read again when its version changes. The last one stays until the new one comes; null while
 * there is none (a failed read is in the Client messages), or no `entity` to ask about.
 */
export function useSheet(entity: Resource | undefined): CreatureSheet | null {
  const { authRequest } = useAuth();
  const [known, setKnown] = useState<{ id: string; sheet: CreatureSheet } | null>(null);
  const id = entity?.id;
  const version = entity?.version;
  useEffect(() => {
    if (id === undefined || version === undefined) return;
    let left = false;
    readOnce(authRequest, { id, version }).then(
      (sheet) => {
        if (!left) setKnown({ id, sheet });
      },
      () => {
        if (!left) setKnown(null);
      },
    );
    return () => {
      left = true;
    };
  }, [authRequest, id, version]);
  return known && known.id === id ? known.sheet : null;
}
