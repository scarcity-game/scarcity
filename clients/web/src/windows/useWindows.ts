import { useCallback, useMemo, useState } from 'react';
import { type Preference, readPreference, writePreference } from '../prefs/store.ts';

/** What a window shows: one of the user's own things, the log, or a `stash` or any other `thing` by its id. */
export type WindowSpec =
  | { kind: 'character' | 'inventory' | 'equipment' | 'skills' | 'log' }
  | { kind: 'stash' | 'thing'; id: string };

/** Pixels from the top left of the area screen. */
export interface Place {
  x: number;
  y: number;
}

type Places = Readonly<Record<string, Place>>;

function isPlace(value: unknown): value is Place {
  if (typeof value !== 'object' || value === null) return false;
  return Number.isFinite(Reflect.get(value, 'x')) && Number.isFinite(Reflect.get(value, 'y'));
}

/** Where the user left the windows of their own things. Those of others open docked. */
const PLACES: Preference<Places> = {
  storageKey: 'scarcity.windows.v1',
  fallback: {},
  parse: (stored) =>
    typeof stored === 'object' && stored !== null
      ? Object.fromEntries(Object.entries(stored).filter(([, place]) => isPlace(place)))
      : undefined,
};

/** Those too wide for the column always float: the log at the bottom left, over the actions and some of the map. */
const UNDOCKED: Places = { log: { x: 8, y: 330 } };

/** A window's key: there is one for each thing it can show. */
export function keyOfWindow(spec: WindowSpec): string {
  return 'id' in spec ? `${spec.kind} ${spec.id}` : spec.kind;
}

export interface Windows {
  /** In the order they were opened. */
  open: readonly WindowSpec[];
  /** Opens it, or brings it to the front. */
  show: (spec: WindowSpec) => void;
  close: (key: string) => void;
  toggle: (spec: WindowSpec) => void;
  isOpen: (spec: WindowSpec) => boolean;
  /** Where it floats; undefined while it is docked in its column. */
  placeOf: (key: string) => Place | undefined;
  /** Undocks it, or moves it; null docks it. */
  move: (key: string, place: Place | null) => void;
  /** Higher is nearer the front. */
  layerOf: (key: string) => number;
  raise: (key: string) => void;
}

function without(places: Places, key: string): Places {
  return Object.fromEntries(Object.entries(places).filter(([each]) => each !== key));
}

/** Those of the user's own things have a key without an id. */
function isRemembered(key: string): boolean {
  return !key.includes(' ');
}

function usePlaces() {
  const [places, setPlaces] = useState<Places>(() => readPreference(PLACES));
  const move = useCallback((key: string, place: Place | null) => {
    setPlaces((was) => (place ? { ...was, [key]: place } : without(was, key)));
    if (!isRemembered(key)) return;
    const kept = readPreference(PLACES);
    writePreference(PLACES, place ? { ...kept, [key]: place } : without(kept, key));
  }, []);
  return { places, move };
}

/** The open windows of an area page, where they float, and which is in front. */
export function useWindows(): Windows {
  const [open, setOpen] = useState<readonly WindowSpec[]>([]);
  const [stack, setStack] = useState<readonly string[]>([]);
  const { places, move } = usePlaces();
  return useMemo(() => {
    function raise(key: string) {
      if (stack.at(-1) !== key) setStack([...stack.filter((each) => each !== key), key]);
    }
    function isOpen(spec: WindowSpec) {
      return open.some((each) => keyOfWindow(each) === keyOfWindow(spec));
    }
    function show(spec: WindowSpec) {
      if (!isOpen(spec)) setOpen([...open, spec]);
      raise(keyOfWindow(spec));
    }
    function close(key: string) {
      setOpen(open.filter((each) => keyOfWindow(each) !== key));
    }
    return {
      ...{ open, show, close, isOpen, move, raise },
      toggle: (spec) => (isOpen(spec) ? close(keyOfWindow(spec)) : show(spec)),
      placeOf: (key) => places[key] ?? UNDOCKED[key],
      layerOf: (key) => stack.indexOf(key) + 1,
    };
  }, [open, stack, places, move]);
}
