import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router';
import { getWhere } from '../api/where.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import { ownEntity } from '../game/turn.ts';
import type { Resource } from '../resources/cache.ts';
import { areaPath } from '../resources/routeIds.ts';
import type { Heights } from './HeldPlace.tsx';
import { useSetOut, type OnSetOut } from './useSetOut.ts';
import { useStairsTrip, type Crossing } from './useStairsTrip.ts';

/** How long a follower waits to learn where the entity went, or for it to come back, then takes it to be gone. */
export const LOST_MS = 10_000;
/** How long after a question that failed it is asked again. */
const RETRY_MS = 1000;

/** The entity this spectator follows (browser state, never game state), if any. Off by default. */
export interface Following {
  followedId: string | null;
  /** Counts the calls of `follow`: each one frames the map afresh, even on the entity it follows. */
  framing: number;
  /** Follows `id` and frames the map on it (its vision, else magnified). */
  follow: (id: string) => void;
  stop: () => void;
  /** The user's own character on the stairs, whatever is followed. */
  crossing: Crossing | null;
  /** To be told when the user's own character is sent to take stairs. */
  onSetOut: OnSetOut;
  heights: Heights;
}

/** The user's own entity in this area, if it is there. */
function useOwnId({ areaId, resources }: Where): string | undefined {
  const { user } = useAuth();
  return user ? ownEntity(resources.get(areaId), resources, user.id)?.entity.id : undefined;
}

/** The user's own entity last seen in this area: once it has left, the area no longer says. */
function useOwnSeen(where: Where) {
  const { areaId } = where;
  const ownId = useOwnId(where);
  const [seen, setSeen] = useState<{ areaId: string; id: string } | null>(null);
  const known = seen?.areaId === areaId ? seen.id : null;
  if (ownId !== undefined && ownId !== known) setSeen({ areaId, id: ownId });
  const forget = useCallback(() => setSeen(null), []);
  return { id: known, forget };
}

/**
 * What the map follows, and the move to another area with the followed entity, or with the user's own, whether or not
 * the map follows that.
 */
export function useFollowing(where: Where): Following {
  const [followedId, setFollowedId] = useState<string | null>(null);
  const [framing, setFraming] = useState(0);
  const follow = useCallback((id: string) => {
    setFollowedId(id);
    setFraming((count) => count + 1);
  }, []);
  const stop = useCallback(() => setFollowedId(null), []);
  const own = useOwnSeen(where);
  const { forget } = own;
  const onLost = useCallback(() => {
    stop();
    forget();
  }, [stop, forget]);
  const toArea = useFollowAcross({ ...where, followedId: own.id ?? followedId, onLost });
  const { setOut, onSetOut } = useSetOut();
  const crossing = useStairsTrip({ ...where, ownId: own.id, toArea, setOut });
  const [heights] = useState<Heights>(() => ({ controls: 0, views: 0 }));
  return { followedId, framing, follow, stop, crossing, onSetOut, heights };
}

export function holds(
  resources: ReadonlyMap<string, Resource>,
  areaId: string,
  entityId: string | null,
) {
  return entityId !== null && (resources.get(areaId)?.children.includes(entityId) ?? false);
}

/** The area page, and what it holds now. */
export interface Where {
  resources: ReadonlyMap<string, Resource>;
  areaId: string;
  gameId: string;
}

interface FollowAcross extends Where {
  followedId: string | null;
  /** The entity left this area, and the server doesn't say where to. */
  onLost: () => void;
}

/**
 * The area the server says `entityId` went to from `areaId`: null when it knows of none, undefined until it answers,
 * and for no entity.
 */
function useWhereabouts(entityId: string | null, areaId: string): string | null | undefined {
  const { authRequest } = useAuth();
  const [found, setFound] = useState<{ key: string; area: string | null } | null>(null);
  const key = `${areaId}|${entityId}`;
  useEffect(() => {
    if (entityId === null) return;
    const asking = new AbortController();
    let timer: ReturnType<typeof setTimeout> | undefined;
    function ask(id: string) {
      getWhere(authRequest, id, areaId, asking.signal).then(
        (place) => {
          if (!asking.signal.aborted) setFound({ key, area: place?.area ?? null });
        },
        () => {
          if (!asking.signal.aborted) timer = setTimeout(() => ask(id), RETRY_MS);
        },
      );
    }
    ask(entityId);
    return () => {
      asking.abort();
      clearTimeout(timer);
    };
  }, [authRequest, entityId, areaId, key]);
  return entityId !== null && found?.key === key ? found.area : undefined;
}

/**
 * A follower goes where the followed entity goes: when it leaves this area (stairs) the spectator
 * moves to the area the server says it is in, and follows on there; the entity may still be
 * between areas, and turns up when it arrives. One the server doesn't know the way of is waited for
 * for {@link LOST_MS}. Without a followed entity nothing moves the spectator, whoever leaves.
 */
export function useFollowAcross(props: FollowAcross): string | null | undefined {
  const { resources, areaId, gameId, followedId, onLost } = props;
  const navigate = useNavigate();
  const here = holds(resources, areaId, followedId);
  // The area and entity this spectator has seen the entity in: it can only leave from there.
  const key = `${areaId}|${followedId}`;
  const [seenKey, setSeenKey] = useState<string | null>(null);
  if (here && seenKey !== key) setSeenKey(key);
  const gone = followedId !== null && !here && seenKey === key;
  const toArea = useWhereabouts(gone ? followedId : null, areaId);
  useEffect(() => {
    if (!toArea || toArea === areaId) return;
    navigate(areaPath(gameId, toArea), { replace: true });
  }, [toArea, areaId, gameId, navigate]);
  const waiting = gone && !toArea;
  useEffect(() => {
    if (!waiting) return;
    const timer = setTimeout(onLost, LOST_MS);
    return () => clearTimeout(timer);
  }, [waiting, onLost]);
  return toArea;
}
