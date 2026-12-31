import { useEffect, useRef, useState } from 'react';
import { stairsDirection } from '../inspector/facts.ts';
import { useStairsDestination } from '../inspector/useStairsDestination.ts';
import type { Resource } from '../resources/cache.ts';
import { pointOf, textField, type Point } from '../resources/fields.ts';
import { resourceName } from '../resources/resourceName.ts';
import { pickStairsArt } from './stairsArt.ts';
import { holds, LOST_MS, type Where } from './useFollowing.ts';
import { onStairs, type SetOut } from './useSetOut.ts';

/** A crossing quicker than this shows no screen on the page it starts from. */
export const SHOW_AFTER_MS = 300;

/** The user's own character on its way by stairs. */
export interface Crossing {
  /** Where it is going, as far as the client knows. */
  words: string;
  /** The scene drawn behind the words, the same all the way. */
  art: string;
  /** Whether the screen is up: not for the first moment. */
  shown: boolean;
}

interface Trip {
  id: string;
  from: string;
  /** The area the server says it went to. */
  to: string | undefined;
  stairs: Resource | undefined;
  art: string;
  /** Given up: nothing is shown, and it doesn't start again. */
  over: boolean;
}

interface Watch extends Where {
  /** The user's own entity as far as this page knows; null before it is seen, and once given up. */
  ownId: string | null;
  /** What the server says of where it went (`useWhereabouts`). */
  toArea: string | null | undefined;
  /** When it was last sent to take stairs. */
  setOut: SetOut | null;
}

/** The stairs of the area nearest to `at`: those it left by. */
function stairsAt({ resources, areaId }: Watch, at: Point | null): Resource | undefined {
  if (at === null) return undefined;
  function away(stairs: Resource) {
    const point = pointOf(stairs.position);
    return point ? Math.hypot(point.x - at!.x, point.y - at!.y) : Infinity;
  }
  return (resources.get(areaId)?.children ?? [])
    .map((id) => resources.get(id))
    .filter((found): found is Resource => !!found && stairsDirection(found) !== undefined)
    .sort((one, other) => away(one) - away(other))[0];
}

function tripOf(id: string, from: string, stairs: Resource | undefined): Trip {
  return { id, from, to: undefined, stairs, art: pickStairsArt(), over: false };
}

/** The trip it has just begun: it was sent to take stairs, or is gone. */
function begun(watch: Watch, at: Point | null): Trip | null {
  const { resources, areaId, ownId, setOut } = watch;
  if (onStairs(setOut, watch)) return tripOf(setOut.id, areaId, resources.get(setOut.stairs));
  if (ownId === null || !resources.has(areaId) || holds(resources, areaId, ownId)) return null;
  return tripOf(ownId, areaId, stairsAt(watch, at));
}

/** It is in the area shown and not about to leave it, or the user went to look at another one. */
function ended({ id, from, to }: Trip, watch: Watch): boolean {
  const { resources, areaId, setOut } = watch;
  if (areaId !== from && areaId !== to) return true;
  return resources.has(id) && holds(resources, areaId, id) && !onStairs(setOut, watch);
}

/** On the page it left: the client forgot it as lost, or the server knows of no way it went. */
function givenUp({ from }: Trip, { areaId, ownId, toArea }: Watch): boolean {
  return areaId === from && (ownId === null || toArea === null || toArea === from);
}

function nextTrip(trip: Trip | null, watch: Watch, at: Point | null): Trip | null {
  if (trip === null) return begun(watch, at);
  if (ended(trip, watch)) return null;
  const to = trip.to ?? watch.toArea ?? undefined;
  const over = trip.over || givenUp(trip, watch);
  return to === trip.to && over === trip.over ? trip : { ...trip, to, over };
}

/** For a character that doesn't arrive in the area it went to, once that one is here. */
function useArrivalLimit(waiting: boolean, giveUp: () => void) {
  useEffect(() => {
    if (!waiting) return;
    const timer = setTimeout(giveUp, LOST_MS);
    return () => clearTimeout(timer);
  }, [waiting, giveUp]);
}

/** Whether the trip `key` has lasted {@link SHOW_AFTER_MS}. */
function useDue(key: string | null): boolean {
  const [due, setDue] = useState<string | null>(null);
  useEffect(() => {
    if (key === null) return;
    const timer = setTimeout(() => setDue(key), SHOW_AFTER_MS);
    return () => {
      clearTimeout(timer);
      setDue(null);
    };
  }, [key]);
  return key !== null && due === key;
}

const NO_STAIRS: Resource = { id: '', resourceKind: 'entity', version: 0, children: [] };

/** "Going down to Dungeon 3…"; older stairs don't name their area, which is read then. */
function useWords(stairs: Resource | undefined): string {
  const leadsTo = textField(stairs, 'leadsTo');
  const read = useStairsDestination(stairs && leadsTo === undefined ? stairs : NO_STAIRS);
  const name = leadsTo ?? (read.status === 'found' ? resourceName(read.area) : undefined);
  const direction = stairs && stairsDirection(stairs);
  return direction && name ? `Going ${direction} to ${name}…` : 'Taking the stairs…';
}

/**
 * The crossing of the user's own character, from when it is sent to take the stairs until it is in the next area,
 * across the change of page. The server says that it left only once the next area is made and has caught up, which is
 * most of the wait. Null when there is none, and once it is given up.
 */
export function useStairsTrip(watch: Watch): Crossing | null {
  const trip = useTrip(watch, useLastPoint(watch));
  return useScreen(watch, trip);
}

/** Where the own character last stood in the area shown. */
function useLastPoint({ resources, areaId, ownId }: Watch): Point | null {
  const at = useRef<Point | null>(null);
  if (ownId !== null && holds(resources, areaId, ownId)) {
    at.current = pointOf(resources.get(ownId)?.position);
  }
  return at.current;
}

/** Fetches the scene as soon as the way starts, so it is there when the screen is. */
function usePreload(art: string | undefined): void {
  useEffect(() => {
    if (art) new Image().src = art;
  }, [art]);
}

/** The trip there is now, and how to give it up. */
function useTrip(watch: Watch, at: Point | null) {
  const [trip, setTrip] = useState<Trip | null>(null);
  const next = nextTrip(trip, watch, at);
  if (next !== trip) setTrip(next);
  const [giveUp] = useState(() => () => setTrip((now) => now && { ...now, over: true }));
  const words = useWords(next?.stairs);
  usePreload(next?.art);
  return { trip: next, words, giveUp };
}

/** What is shown of the trip: at once on the page it went to, else after a moment. */
function useScreen(
  { resources, areaId }: Watch,
  { trip, words, giveUp }: ReturnType<typeof useTrip>,
): Crossing | null {
  const moved = trip !== null && areaId !== trip.from;
  useArrivalLimit(moved && !trip.over && resources.has(areaId), giveUp);
  const due = useDue(trip && `${trip.id}|${trip.from}`);
  if (trip === null || trip.over) return null;
  return { words, art: trip.art, shown: moved || due };
}
