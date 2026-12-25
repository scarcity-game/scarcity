import { useEffect, useRef } from 'react';
import { isPlainKey, isWithin, OWN_KEYS } from './useStepKeys.ts';

/** Runs `act` when the letter `key` is pressed, wherever the focus is but where letters mean something else. */
export function useActionKey(key: string, act: () => void): void {
  const latest = useRef(act);
  latest.current = act;
  useEffect(() => {
    function onKey(event: KeyboardEvent) {
      if (event.key.toLowerCase() !== key || event.repeat || !isPlainKey(event)) return;
      if (isWithin(event.target, OWN_KEYS)) return;
      event.preventDefault();
      latest.current();
    }
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [key]);
}
