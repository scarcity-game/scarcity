// How what arrives is put together (docs/chat.md, "Live"): by id and revision.
import type { ChatMessage } from './chatApi.ts';

/** A long session keeps the newest this many. */
export const CHAT_CAP = 500;

/**
 * `held` with what `arrived` from a GET, a frame or an answer: of each id the highest revision, in
 * order of id. `held` itself when nothing in `arrived` is news.
 */
export function merged(
  held: readonly ChatMessage[],
  arrived: readonly ChatMessage[],
): readonly ChatMessage[] {
  const byId = new Map(held.map((message) => [message.id, message]));
  let changed = false;
  for (const message of arrived) {
    const known = byId.get(message.id);
    if (known && known.revision >= message.revision) continue;
    byId.set(message.id, message);
    changed = true;
  }
  if (!changed) return held;
  return [...byId.values()].sort((left, right) => left.id - right.id).slice(-CHAT_CAP);
}
