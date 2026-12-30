import { createContext, useContext, useMemo } from 'react';
import { threatsPath, type Threat, type ThreatsAnswer } from '../api/threats.ts';
import type { Resource } from '../resources/cache.ts';
import { targetsOf } from './control/target.ts';
import { useOdds } from './control/useOdds.ts';

export type Threats = ReadonlyMap<string, Threat>;

const NONE: Threats = new Map();

/** The threats of the area page: the map, the lists and the windows show them. */
export const ThreatsContext = createContext<Threats>(NONE);

/** How dangerous the creature `id` is to the user's entity; undefined while that isn't known. */
export function useThreat(id: string | undefined): Threat | undefined {
  return useContext(ThreatsContext).get(id ?? '');
}

/** How dangerous each creature in sight of the user's `own` entity is to it; none without one. */
export function useThreats(
  own: Resource | undefined,
  view: ReadonlyMap<string, Resource>,
): Threats {
  const versions = useMemo(
    () => (own ? [own, ...targetsOf(own, view)].map(({ id, version }) => `${id} ${version}`) : []),
    [own, view],
  );
  const path = own && versions.length > 1 ? threatsPath(own.id) : null;
  const answer = useOdds<ThreatsAnswer>(path, versions.join());
  return useMemo(
    () => (answer ? new Map(answer.threats.map((each) => [each.entity, each])) : NONE),
    [answer],
  );
}
