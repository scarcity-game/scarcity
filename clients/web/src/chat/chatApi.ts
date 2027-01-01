// The chat room's HTTP API (docs/chat.md).
import { numberField, textField } from '../resources/fields.ts';
import type { Request } from '../resources/worldApi.ts';

export interface ChatMessage {
  /** The order and the identity of a message; it rises with every one. */
  id: number;
  username: string;
  /** Plain text, never markup. */
  text: string;
  /** ISO 8601 UTC. */
  sentAt: string;
}

export interface ChatListing {
  /** The newest of the room, oldest first. */
  messages: ChatMessage[];
  mayDelete: boolean;
}

/** The message of a socket frame; undefined when it isn't one. */
export function chatMessageOf(value: unknown): ChatMessage | undefined {
  const id = numberField(value, 'id');
  const username = textField(value, 'username');
  const text = textField(value, 'text');
  const sentAt = textField(value, 'sentAt');
  if (id === undefined || username === undefined || text === undefined || sentAt === undefined) {
    return undefined;
  }
  return { id, username, text, sentAt };
}

const MESSAGES = '/api/chat/messages';

export function fetchChat(request: Request): Promise<ChatListing> {
  return request<ChatListing>(MESSAGES);
}

export function postChat(request: Request, text: string): Promise<ChatMessage> {
  return request<ChatMessage>(MESSAGES, { method: 'POST', body: { text } });
}

export function deleteChat(request: Request, id: number): Promise<void> {
  return request<void>(`${MESSAGES}/${id}`, { method: 'DELETE' });
}
