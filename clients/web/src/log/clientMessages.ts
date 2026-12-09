import { useSyncExternalStore } from 'react';

/**
 * The client's own messages (epic #261, #264): what the browser saw go wrong or come right, kept
 * in memory for the session and shown in the Client tab. They have no `seq`: no cause links, not
 * selectable, never replayed. This is the one place REST code (`apiRequest`) and socket code
 * (`SubscriptionsClient`) report into. Message text never holds a token or a header.
 */
export type ClientMessageType = 'rest-error' | 'ws-error' | 'connection';

export interface ClientMessage {
  category: 'client';
  type: ClientMessageType;
  level: number;
  /** ISO 8601 UTC, like a log entry's `wallTime`; the Client tab merges by it. */
  wallTime: string;
  text: string;
}

export const REST_ERROR_LEVEL = 8;
export const WS_ERROR_LEVEL = 9;
export const CONNECTION_LEVEL = 5;

/** The newest this many messages are kept; older ones are dropped. */
export const CLIENT_MESSAGE_CAP = 500;
/** The same failed request reported again within this long is dropped (a poll against a down server). */
export const REPEAT_WINDOW_MS = 30_000;

let messages: readonly ClientMessage[] = [];
const listeners = new Set<() => void>();
let lastRest: { text: string; at: number } | null = null;

function publish(next: readonly ClientMessage[]): void {
  messages = next;
  for (const listener of [...listeners]) listener();
}

/** Records a message; `now` is injectable for tests. */
export function reportClientMessage(
  type: ClientMessageType,
  level: number,
  text: string,
  now: Date = new Date(),
): void {
  const message: ClientMessage = {
    category: 'client',
    type,
    level,
    wallTime: now.toISOString(),
    text,
  };
  const next = [...messages, message];
  publish(next.length > CLIENT_MESSAGE_CAP ? next.slice(next.length - CLIENT_MESSAGE_CAP) : next);
}

/** A failed REST request; the same text again within `REPEAT_WINDOW_MS` is not recorded twice. */
export function reportRestError(text: string, now: Date = new Date()): void {
  if (lastRest && lastRest.text === text && now.getTime() - lastRest.at < REPEAT_WINDOW_MS) return;
  lastRest = { text, at: now.getTime() };
  reportClientMessage('rest-error', REST_ERROR_LEVEL, text, now);
}

export function reportSocketError(text: string): void {
  reportClientMessage('ws-error', WS_ERROR_LEVEL, text);
}

export function reportConnection(text: string): void {
  reportClientMessage('connection', CONNECTION_LEVEL, text);
}

export function getClientMessages(): readonly ClientMessage[] {
  return messages;
}

function subscribe(listener: () => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export function useClientMessages(): readonly ClientMessage[] {
  return useSyncExternalStore(subscribe, getClientMessages, getClientMessages);
}

/** Empties the store (tests only: a session keeps its messages). */
export function clearClientMessages(): void {
  lastRest = null;
  publish([]);
}
