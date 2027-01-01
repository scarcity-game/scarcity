// A game's chat room over HTTP (docs/chat.md).
import { numberField, textField } from '../resources/fields.ts';
import type { Request } from '../resources/worldApi.ts';

export interface ChatMessage {
  /** The order and the identity of a message; it rises with every one. */
  id: number;
  /** Rises with every edit and the deletion; of two copies, the higher one is the message. */
  revision: number;
  /** The sender's username. */
  speaker: string;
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
  revisions: { revision: number; text: string; writtenAt: string }[];
  deletedAt?: string;
}

/** What every message has, deleted or not; undefined when `value` lacks some of it. */
function headOf(value: unknown) {
  const id = numberField(value, 'id');
  const revision = numberField(value, 'revision');
  const speaker = textField(value, 'speaker');
  const sentAt = textField(value, 'sentAt');
  if (id === undefined || revision === undefined || !speaker || !sentAt) return undefined;
  return { id, revision, speaker, sentAt };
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

/** One game's room: which game, and what asks for it. */
export interface ChatRoom {
  gameId: string;
  request: Request;
}

function ask<T>(room: ChatRoom, path = '', options?: Parameters<Request>[1]): Promise<T> {
  const game = encodeURIComponent(room.gameId);
  return room.request<T>(`/api/chat/games/${game}/messages${path}`, options);
}

export function fetchChat(room: ChatRoom): Promise<ChatListing> {
  return ask(room);
}

export function postChat(room: ChatRoom, text: string): Promise<ChatMessage> {
  return ask(room, '', { method: 'POST', body: { text } });
}

export function putChat(room: ChatRoom, id: number, text: string): Promise<ChatMessage> {
  return ask(room, `/${id}`, { method: 'PUT', body: { text } });
}

export function deleteChat(room: ChatRoom, id: number): Promise<ChatMessage> {
  return ask(room, `/${id}`, { method: 'DELETE' });
}

export function fetchChatHistory(room: ChatRoom, id: number): Promise<ChatHistory> {
  return ask(room, `/${id}/history`);
}
