import { useEffect, useRef } from 'react';
import { isWithin, OWN_KEYS } from '../game/control/useStepKeys.ts';
import { keyOf, useKeyOf } from './bindings.ts';
import type { Command } from './commands.ts';

/** Tab moves the focus, so as a command's key it works only from the map or from nowhere. */
function isFree(key: string, target: EventTarget | null): boolean {
  if (key !== 'Tab') return !isWithin(target, OWN_KEYS);
  return target === document.body || isWithin(target, '.room-svg');
}

/**
 * Runs `act` when the key of `command` is pressed, wherever the focus is but where keys mean something else. Null: there
 * is nothing to do now, and the key keeps its usual meaning.
 */
export function useCommandKey(command: Command, act: (() => void) | null): void {
  const key = useKeyOf(command);
  const latest = useRef(act);
  latest.current = act;
  useEffect(() => {
    if (key === null) return;
    function onKey(event: KeyboardEvent) {
      if (event.defaultPrevented || event.repeat || keyOf(event) !== key) return;
      if (latest.current === null || !isFree(key!, event.target)) return;
      event.preventDefault();
      latest.current();
    }
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [key]);
}
