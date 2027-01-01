// A chat field can go while the player is typing in it: the area changes under them, or another user
// signs in. The keys that were meant for it must not reach the game, where one can kill a character, so
// they do nothing until the player clicks or presses Escape.
import { useSyncExternalStore } from 'react';
import { Listeners } from '../listeners.ts';

let held = false;
const listeners = new Listeners();

function swallow(event: KeyboardEvent): void {
  // The browser's own shortcuts stay.
  if (event.ctrlKey || event.metaKey) return;
  event.preventDefault();
  event.stopPropagation();
  if (event.key === 'Escape') releaseKeys();
}

function set(next: boolean): void {
  if (held === next) return;
  held = next;
  const change = next ? 'addEventListener' : 'removeEventListener';
  window[change]('keydown', swallow as EventListener, true);
  window[change]('pointerdown', releaseKeys, true);
  listeners.notify();
}

export function holdKeys(): void {
  set(true);
}

export function releaseKeys(): void {
  set(false);
}

export function useKeysHeld(): boolean {
  return useSyncExternalStore(listeners.subscribe, () => held);
}
