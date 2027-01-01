// What of the chat the user has looked at, remembered in this browser for each user.
import { readPreference, usePreference, writePreference, type Preference } from '../prefs/store.ts';
import type { ChatMessage } from './chatApi.ts';

/** Nothing remembered: the room was never loaded here. */
const NEVER = -1;

/** The id of the newest message the user has seen (`scarcity.chatSeen.<user id>.v1`). */
export function seenPreference(userId: string): Preference<number> {
  return {
    storageKey: `scarcity.chatSeen.${userId}.v1`,
    fallback: NEVER,
    parse: (stored) =>
      typeof stored === 'number' && Number.isInteger(stored) && stored >= 0 ? stored : undefined,
  };
}

export function markSeen(userId: string, newest: number): void {
  const preference = seenPreference(userId);
  if (newest > readPreference(preference)) writePreference(preference, newest);
}

/** What was said before this browser first loaded the room is not new. */
export function markSeenAtLoad(userId: string, newest: number): void {
  const preference = seenPreference(userId);
  if (readPreference(preference) === NEVER) writePreference(preference, newest);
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
  username: string | null;
  messages: readonly ChatMessage[];
}): number {
  const [seen] = usePreference(seenPreference(chat.userId ?? ''));
  return unreadCount(chat.messages, chat.username, seen);
}
