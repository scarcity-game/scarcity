// Which key does what: the defaults of `commands.ts`, and what the user changed of them.
import { type Preference, usePreference } from '../prefs/store.ts';
import { COMMANDS, type Command } from './commands.ts';

/** The changed ones only: a key, or null for a command that lost its key to another. */
type Changes = Readonly<Partial<Record<Command, string | null>>>;

const NONE: Changes = {};

/** Never a command's: the arrows step, Esc ends things, and the others press buttons. */
const RESERVED: ReadonlySet<string> = new Set([
  ...['ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight', 'Escape', 'Enter', ' '],
  ...['Shift', 'Control', 'Alt', 'AltGraph', 'Meta', 'CapsLock', 'Dead', 'Unidentified'],
]);

function isKey(value: unknown): value is string | null {
  return value === null || (typeof value === 'string' && value !== '' && !RESERVED.has(value));
}

function changesOf(stored: unknown): Changes | undefined {
  if (typeof stored !== 'object' || stored === null) return undefined;
  const known = COMMANDS.flatMap(({ id }) => {
    const value: unknown = Reflect.get(stored, id);
    return value !== undefined && isKey(value) ? [[id, value] as const] : [];
  });
  return Object.fromEntries(known);
}

export const KEYS: Preference<Changes> = {
  storageKey: 'scarcity.keys.v1',
  fallback: NONE,
  parse: changesOf,
};

export function keyIn(changes: Changes, command: Command): string | null {
  const changed = changes[command];
  return changed === undefined ? COMMANDS.find(({ id }) => id === command)!.key : changed;
}

/** The changes with `key` given to `command`; whichever had it has none. */
export function rebound(changes: Changes, command: Command, key: string): Changes {
  const robbed = COMMANDS.filter(({ id }) => id !== command && keyIn(changes, id) === key);
  return { ...changes, ...Object.fromEntries(robbed.map(({ id }) => [id, null])), [command]: key };
}

/**
 * The name of the key pressed: a letter as it is without Shift ("s"), "Shift+s" with it, and any other as the browser
 * names it. Null for one that can't be a command's, as with Ctrl, Alt or Meta.
 */
export function keyOf(event: KeyboardEvent): string | null {
  if (event.ctrlKey || event.altKey || event.metaKey || RESERVED.has(event.key)) return null;
  const key = plainKey(event.key);
  return event.shiftKey && !isSign(key) ? `Shift+${key}` : key;
}

function plainKey(key: string): string {
  // The same key as "+" on most keyboards, but for Shift.
  if (key === '=') return '+';
  return key.length === 1 ? key.toLowerCase() : key;
}

/** A character that is no letter, for which Shift is only the way to type it: ">". */
function isSign(key: string): boolean {
  return key.length === 1 && key.toLowerCase() === key.toUpperCase();
}

/** "S", "⇧S", "Tab". */
export function shownKey(key: string): string {
  const shifted = key.startsWith('Shift+');
  const name = shifted ? key.slice('Shift+'.length) : key;
  return `${shifted ? '⇧' : ''}${name.length === 1 ? name.toUpperCase() : name}`;
}

/** The key of `command` now; null when it has none. */
export function useKeyOf(command: Command): string | null {
  const [changes] = usePreference(KEYS);
  return keyIn(changes, command);
}
