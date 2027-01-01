// What of the chat the user has looked at, remembered in this browser for each user and game.
import { readPreference, usePreference, writePreference, type Preference } from '../prefs/store.ts';
import type { ChatMessage } from './chatApi.ts';

/** Nothing remembered: the room was never loaded here, or long ago. */
const NEVER = -1;

/** How many rooms are remembered, so that games coming and going don't fill the storage. */
export const SEEN_ROOMS = 50;

/** Per user and game, the id of the newest message seen; the room looked at last comes last. */
type Seen = readonly (readonly [room: string, newest: number])[];

function isEntry(value: unknown): value is Seen[number] {
  if (!Array.isArray(value) || typeof value[0] !== 'string') return false;
  return Number.isInteger(value[1]) && (value[1] as number) >= 0;
}

export const SEEN: Preference<Seen> = {
  storageKey: 'scarcity.chatSeen.v1',
  fallback: [],
  parse: (stored) => (Array.isArray(stored) ? stored.filter(isEntry) : undefined),
};

/** Whose view of which game's room. */
export interface Reader {
  userId: string;
  gameId: string;
}

function roomOf({ userId, gameId }: Reader): string {
  return `${userId} ${gameId}`;
}

function seenIn(seen: Seen, reader: Reader): number {
  const room = roomOf(reader);
  return seen.find(([each]) => each === room)?.[1] ?? NEVER;
}

export function seenNewest(reader: Reader): number {
  return seenIn(readPreference(SEEN), reader);
}

function remember(reader: Reader, newest: number): void {
  const seen = readPreference(SEEN);
  const room = roomOf(reader);
  if (seen.at(-1)?.[0] === room && seen.at(-1)?.[1] === newest) return;
  const others = seen.filter(([each]) => each !== room);
  writePreference(SEEN, [...others, [room, newest] as const].slice(-SEEN_ROOMS));
}

export function markSeen(reader: Reader, newest: number): void {
  remember(reader, Math.max(newest, seenNewest(reader)));
}

/** What was said before this browser first loaded the room is not new. */
export function markSeenAtLoad(reader: Reader, newest: number): void {
  const seen = seenNewest(reader);
  remember(reader, seen === NEVER ? newest : seen);
}

/** How many of others' messages are newer than what was seen. An edit or a deletion is not new. */
export function unreadCount(
  messages: readonly ChatMessage[],
  username: string | null,
  seen: number,
): number {
  if (seen === NEVER) return 0;
  return messages.filter(
    (message) => message.id > seen && message.username !== username && !message.deletedAt,
  ).length;
}

export function useUnread(chat: {
  userId: string | null;
  gameId: string | null;
  username: string | null;
  messages: readonly ChatMessage[];
}): number {
  const [seen] = usePreference(SEEN);
  const { userId, gameId } = chat;
  if (userId === null || gameId === null) return 0;
  return unreadCount(chat.messages, chat.username, seenIn(seen, { userId, gameId }));
}
