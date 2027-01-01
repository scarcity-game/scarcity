import { useCallback, useMemo, useState } from 'react';
import type { Picked } from '../game/control/EquipmentPanel.tsx';
import type { ConfiguredCommand } from '../keys/commands.ts';
import { usePopups, type Popups } from './usePopups.ts';
import { type Preference, readPreference, writePreference } from '../prefs/store.ts';

/** What a window shows: one of the user's own things, the log, the game's chat, or a `stash` or any other `thing` by its id. */
export type WindowSpec =
  | OwnSpec
  | SettingsSpec
  | { kind: 'log' }
  | { kind: 'chat' }
  | { kind: 'thing'; id: string }
  | PartSpec
  | OddsSpec;

/** What the button of a command goes by. */
export interface SettingsSpec {
  kind: 'settings';
  of: ConfiguredCommand;
}

/** What the user has and is, or a stash they are at. */
export type OwnSpec =
  | { kind: 'character' | 'inventory' | 'skills' }
  /** With the item whose change it previews. */
  | { kind: 'equipment'; picked?: Picked }
  | { kind: 'stash'; id: string };

/** One part of a creature's sheet (`sheetParts.ts`), or the curve behind the share one `source` has of it. */
export interface PartSpec {
  kind: 'part';
  id: string;
  part: string;
  source?: string;
}

/** What a strike of the creature at `target` would draw, or a throw of `item` at it. */
export interface OddsSpec {
  kind: 'odds';
  id: string;
  target: string;
  item?: string;
}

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
  const { kind } = spec;
  if (kind === 'part') return [kind, spec.id, spec.part, spec.source ?? ''].join(' ');
  if (kind === 'odds') return [kind, spec.id, spec.target, spec.item ?? ''].join(' ');
  if (kind === 'settings') return `${kind} ${spec.of}`;
  return 'id' in spec ? `${kind} ${spec.id}` : kind;
}

export interface Windows extends Pick<Popups, 'popupOf' | 'popOut' | 'focus'> {
  /** In the order they were opened. */
  open: readonly WindowSpec[];
  /** Opens it, or brings it to the front; one that is open shows what `spec` says now. */
  show: (spec: WindowSpec) => void;
  close: (key: string) => void;
  /** Opens or closes it; one in a browser window comes to the front instead. */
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

/** Which is in front of which: the last one raised is. */
function useLayers() {
  const [stack, setStack] = useState<readonly string[]>([]);
  return useMemo(
    () => ({
      layerOf: (key: string) => stack.indexOf(key) + 1,
      raise(key: string) {
        if (stack.at(-1) !== key) setStack([...stack.filter((each) => each !== key), key]);
      },
    }),
    [stack],
  );
}

/** `open` with `spec`, in the place of the one of its key when there is one. */
function withWindow(open: readonly WindowSpec[], spec: WindowSpec): readonly WindowSpec[] {
  const key = keyOfWindow(spec);
  if (!open.some((each) => keyOfWindow(each) === key)) return [...open, spec];
  return open.map((each) => (keyOfWindow(each) === key ? spec : each));
}

/** The open windows of an area page, where they float, and which is in front. */
export function useWindows(): Windows {
  const [open, setOpen] = useState<readonly WindowSpec[]>([]);
  const layers = useLayers();
  const { places, move } = usePlaces();
  const popups = usePopups();
  return useMemo(() => {
    function isOpen(spec: WindowSpec) {
      return open.some((each) => keyOfWindow(each) === keyOfWindow(spec));
    }
    function show(spec: WindowSpec) {
      setOpen(withWindow(open, spec));
      layers.raise(keyOfWindow(spec));
      popups.focus(keyOfWindow(spec));
    }
    function close(key: string) {
      setOpen(open.filter((each) => keyOfWindow(each) !== key));
      popups.closePopup(key);
    }
    return {
      ...{ ...layers, open, show, close, isOpen, move },
      ...{ popupOf: popups.popupOf, popOut: popups.popOut, focus: popups.focus },
      toggle(spec) {
        if (!isOpen(spec)) show(spec);
        else if (!popups.focus(keyOfWindow(spec))) close(keyOfWindow(spec));
      },
      placeOf: (key) => places[key] ?? UNDOCKED[key],
    };
  }, [open, layers, places, move, popups]);
}
