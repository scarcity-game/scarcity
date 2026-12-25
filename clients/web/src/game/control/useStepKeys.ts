import { useEffect, useRef } from 'react';
import { isArrowKey } from './steps.ts';

const FORM_FIELDS = 'input, select, textarea, [contenteditable]';

/** Widgets with keys of their own (WAI-ARIA), arrows or letters, even for those they ignore: a vertical splitter's up and down. */
export const OWN_KEYS = [
  FORM_FIELDS,
  ...['separator', 'slider', 'spinbutton', 'tablist', 'menu', 'menubar'].map(
    (role) => `[role="${role}"]`,
  ),
  ...['listbox', 'combobox', 'radiogroup', 'tree', 'grid', 'dialog'].map(
    (role) => `[role="${role}"]`,
  ),
].join(', ');

export function isWithin(target: EventTarget | null, selector: string): boolean {
  return target instanceof Element && target.closest(selector) !== null;
}

export function isPlainKey(event: KeyboardEvent): boolean {
  return !(
    event.defaultPrevented ||
    event.altKey ||
    event.ctrlKey ||
    event.metaKey ||
    event.shiftKey
  );
}

export interface StepKeys {
  /** An arrow key, wherever the focus is but where arrow keys mean something else. */
  onArrow: (key: string) => void;
  /** Esc, `inField` when the focus is in a form field. */
  onEscape: (inField: boolean) => void;
}

/** The keys of the user's character, while they have one here (`keys`): the arrows are never the page's then. */
export function useStepKeys(keys: StepKeys | null): void {
  const latest = useRef(keys);
  latest.current = keys;
  const listening = keys !== null;
  useEffect(() => {
    if (!listening) return;
    function onKey(event: KeyboardEvent) {
      if (!isPlainKey(event)) return;
      if (event.key === 'Escape') latest.current?.onEscape(isWithin(event.target, FORM_FIELDS));
      if (!isArrowKey(event.key) || isWithin(event.target, OWN_KEYS)) return;
      event.preventDefault();
      latest.current?.onArrow(event.key);
    }
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [listening]);
}
