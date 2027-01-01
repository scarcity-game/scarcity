// How what arrives is put together (docs/chat.md, "Live"): ids are order and identity.
import type { ChatMessage } from './chatApi.ts';

/** A long session keeps the newest this many. */
export const CHAT_CAP = 500;

function capped(messages: ChatMessage[]): ChatMessage[] {
  return messages.length > CHAT_CAP ? messages.slice(-CHAT_CAP) : messages;
}

/** `held` with `message` in its place; `held` itself when it has one of that id. */
export function withMessage(
  held: readonly ChatMessage[],
  message: ChatMessage,
): readonly ChatMessage[] {
  // A new one nearly always belongs at the end.
  let at = held.length;
  while (at > 0 && held[at - 1]!.id > message.id) at--;
  if (held[at - 1]?.id === message.id) return held;
  return capped([...held.slice(0, at), message, ...held.slice(at)]);
}

/**
 * What a GET's answer makes of `held`: it replaces all from its oldest id up, except what `arrived`
 * since it was asked for. An empty answer is an empty room, and replaces all. What was `deleted`
 * stays away.
 */
export function mergeListing(
  held: readonly ChatMessage[],
  listed: readonly ChatMessage[],
  arrived: ReadonlySet<number>,
  deleted: ReadonlySet<number>,
): ChatMessage[] {
  const from = listed[0]?.id ?? 0;
  const byId = new Map<number, ChatMessage>();
  for (const message of held) {
    if (message.id < from || arrived.has(message.id)) byId.set(message.id, message);
  }
  for (const message of listed) {
    if (!deleted.has(message.id)) byId.set(message.id, message);
  }
  return capped([...byId.values()].sort((left, right) => left.id - right.id));
}
