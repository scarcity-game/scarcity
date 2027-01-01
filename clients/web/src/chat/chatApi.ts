// The chat room's HTTP API (docs/chat.md).
import { numberField, textField } from '../resources/fields.ts';
import type { Request } from '../resources/worldApi.ts';

export interface ChatMessage {
  /** The order and the identity of a message; it rises with every one. */
  id: number;
  /** Rises with every edit and the deletion; of two copies, the higher one is the message. */
  version: number;
  username: string;
  /** Plain text, never markup. A deleted message has none. */
  text?: string;
  /** ISO 8601 UTC, as are the two below. */
  sentAt: string;
  editedAt?: string;
  deletedAt?: string;
}

export interface ChatListing {
  /** The newest of the room, oldest first. */
  messages: ChatMessage[];
}

export interface ChatHistory {
  /** Every text the message has had, oldest first. */
  texts: { text: string; writtenAt: string }[];
  deletedAt?: string;
}

/** What every message has, deleted or not; undefined when `value` lacks some of it. */
function headOf(value: unknown) {
  const id = numberField(value, 'id');
  const version = numberField(value, 'version');
  const username = textField(value, 'username');
  const sentAt = textField(value, 'sentAt');
  if (id === undefined || version === undefined || !username || !sentAt) return undefined;
  return { id, version, username, sentAt };
}

/** The message of a socket frame; undefined when it isn't one. */
export function chatMessageOf(value: unknown): ChatMessage | undefined {
  const head = headOf(value);
  if (!head) return undefined;
  const editedAt = textField(value, 'editedAt');
  const deletedAt = textField(value, 'deletedAt');
  if (deletedAt !== undefined) return { ...head, editedAt, deletedAt };
  const text = textField(value, 'text');
  return text === undefined ? undefined : { ...head, text, editedAt };
}

const MESSAGES = '/api/chat/messages';

export function fetchChat(request: Request): Promise<ChatListing> {
  return request<ChatListing>(MESSAGES);
}

export function postChat(request: Request, text: string): Promise<ChatMessage> {
  return request<ChatMessage>(MESSAGES, { method: 'POST', body: { text } });
}

export function putChat(request: Request, id: number, text: string): Promise<ChatMessage> {
  return request<ChatMessage>(`${MESSAGES}/${id}`, { method: 'PUT', body: { text } });
}

export function deleteChat(request: Request, id: number): Promise<ChatMessage> {
  return request<ChatMessage>(`${MESSAGES}/${id}`, { method: 'DELETE' });
}

export function fetchChatHistory(request: Request, id: number): Promise<ChatHistory> {
  return request<ChatHistory>(`${MESSAGES}/${id}/history`);
}
