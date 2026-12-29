import { useMemo } from 'react';
import { throwOddsPath, type ThrowOdds } from '../../api/odds.ts';
import { PREFS } from '../../prefs/catalogue.ts';
import { usePreference } from '../../prefs/store.ts';
import { isRemembered, type Resource } from '../../resources/cache.ts';
import { throwableItems } from './itemRules.ts';
import { keepOf, type Keep } from './stopAt.ts';
import { useOdds } from './useOdds.ts';

type View = ReadonlyMap<string, Resource>;

/** How far `mover` throws what the Throw control offers first, which the server says for a target. */
function useRange(mover: Resource | undefined, target: Resource | null, view: View) {
  const item = mover && throwableItems(mover, view)[0];
  const path =
    item && target && !isRemembered(target) ? throwOddsPath(mover.id, target.id, item.id) : null;
  // It hardly changes during a walk: once per target is enough.
  return useOdds<ThrowOdds>(path, '')?.range;
}

/** Where the user wants `mover` to stop on its way up to `target`. */
export function useStopAt(
  mover: Resource | undefined,
  target: Resource | null,
  view: View,
): Keep | null {
  const [stopAt] = usePreference(PREFS.stopAt);
  const range = useRange(mover, stopAt === 'throw' ? target : null, view);
  return useMemo(() => (mover ? keepOf(mover, stopAt, range) : null), [mover, stopAt, range]);
}
