// The chat room of the game the page shows (docs/chat.md): kept in memory across its areas, and
// emptied when another game is shown or another user signs in. Filled by GET after every `subscribed`
// of the live socket, then by its `chat` frames. It is no part of the area's log, and no replay
// touches it.
import { useSyncExternalStore } from 'react';
import { errorMessage } from '../api/client.ts';
import type { User } from '../api/auth.ts';
import { Listeners } from '../listeners.ts';
import type { Request } from '../resources/worldApi.ts';
import {
  deleteChat,
  fetchChat,
  fetchChatHistory,
  postChat,
  putChat,
  type ChatHistory,
  type ChatListing,
  type ChatMessage,
  type ChatRoom,
} from './chatApi.ts';
import { releaseKeys } from './keyHold.ts';
import { merged } from './merge.ts';
import { chatProblem, sendable } from './problems.ts';
import { markSeenAtLoad } from './seen.ts';

/** `idle`: the socket hasn't subscribed yet, so nothing was asked. */
export type ChatStatus = 'idle' | 'loading' | 'loaded' | 'failed';

/** A message of one's own while it is being edited. */
export interface ChatEdit {
  draft: string;
  saving: boolean;
  /** Why it wasn't saved. */
  error: string | null;
}

export interface ChatState {
  /** Whose chat this is, and of which game; null before anyone opened an area. */
  userId: string | null;
  gameId: string | null;
  username: string | null;
  /** In order of id. */
  messages: readonly ChatMessage[];
  status: ChatStatus;
  loadError: string | null;
  /** What is in the text field; it stays there until it was sent. */
  draft: string;
  sending: boolean;
  sendError: string | null;
  /** By the id of the message; here, so that they outlast the area they were started in. */
  edits: ReadonlyMap<number, ChatEdit>;
}

const EMPTY: ChatState = {
  userId: null,
  gameId: null,
  username: null,
  messages: [],
  status: 'idle',
  loadError: null,
  draft: '',
  sending: false,
  sendError: null,
  edits: new Map(),
};

/** What is one user's in one game: an answer to a request made for another is dropped. */
interface Session {
  room: ChatRoom | null;
  /** Whether a GET has answered yet. */
  loaded: boolean;
  /** The newest GET: only its outcome says whether the room is loaded. */
  load: number;
}

function newSession(): Session {
  return { room: null, load: 0, loaded: false };
}

let session = newSession();
let state = EMPTY;
const listeners = new Listeners();

function publish(change: Partial<ChatState>): void {
  state = { ...state, ...change };
  listeners.notify();
}

/** Makes the chat `user`'s in `gameId`, asked for with `request`. Any other is forgotten. */
export function enterChat(
  user: Pick<User, 'id' | 'username'>,
  gameId: string,
  request: Request,
): void {
  if (user.id !== state.userId || gameId !== state.gameId) {
    session = newSession();
    publish({ ...EMPTY, userId: user.id, username: user.username, gameId });
  }
  session.room = { gameId, request };
}

/** Empties the store (tests only). */
export function clearChat(): void {
  session = newSession();
  releaseKeys();
  publish(EMPTY);
}

/**
 * An edit or a deletion of a message older than all that are held: taking it would show it with a gap
 * under it.
 */
function isFromBefore(message: ChatMessage, oldest: number | undefined): boolean {
  return message.revision > 1 && oldest !== undefined && message.id < oldest;
}

/** A message of this room, from a frame or an answer: whichever is first, there is one line. */
export function receiveChat(message: ChatMessage): void {
  // Until a GET has answered, what is held doesn't say how far back the room reaches.
  if (session.loaded && isFromBefore(message, state.messages[0]?.id)) return;
  const messages = merged(state.messages, [message]);
  if (messages !== state.messages) publish({ messages });
}

/** A `chat` frame; one of another game is not for this page. */
export function receiveChatFrame(gameId: string, message: ChatMessage): void {
  if (gameId === state.gameId) receiveChat(message);
}

function loaded(listing: ChatListing): void {
  const oldest = listing.messages[0]?.id;
  // What came before the first answer is held to the same rule, now that the answer says how far back.
  const held = session.loaded
    ? state.messages
    : state.messages.filter((message) => !isFromBefore(message, oldest));
  session.loaded = true;
  publish({
    messages: merged(held, listing.messages),
    status: 'loaded',
    loadError: null,
  });
  const { userId, gameId } = state;
  if (userId !== null && gameId !== null) {
    markSeenAtLoad({ userId, gameId }, listing.messages.at(-1)?.id ?? 0);
  }
}

/** Loads the room; after every `subscribed` frame, and when the player tries again. */
export async function loadChat(): Promise<void> {
  const mine = session;
  if (mine.room === null) return;
  const load = ++mine.load;
  publish({ status: 'loading', loadError: null });
  try {
    const listing = await fetchChat(mine.room);
    if (mine === session && load === mine.load) loaded(listing);
  } catch (err) {
    if (mine === session && load === mine.load) {
      publish({ status: 'failed', loadError: errorMessage(err) });
    }
  }
}

/** Makes a change to a message and takes the answer; rejects when it can't. */
async function change(call: (room: ChatRoom) => Promise<ChatMessage>): Promise<void> {
  const mine = session;
  if (mine.room === null) return;
  const message = await call(mine.room);
  if (mine === session) receiveChat(message);
}

/** Deletes one's own message; its history stays. */
export function removeChat(id: number): Promise<void> {
  return change((room) => deleteChat(room, id));
}

/** Every text a message of this room has had; for a line of it, so the room is there. */
export function loadChatHistory(id: number): Promise<ChatHistory> {
  return fetchChatHistory(session.room!, id);
}

function setEdit(id: number, edit: ChatEdit | null): void {
  const edits = new Map(state.edits);
  if (edit) edits.set(id, edit);
  else edits.delete(id);
  publish({ edits });
}

export function startEdit(id: number, text: string): void {
  setEdit(id, { draft: text, saving: false, error: null });
}

export function setEditDraft(id: number, draft: string): void {
  const edit = state.edits.get(id);
  if (edit) setEdit(id, { ...edit, draft });
}

export function closeEdit(id: number): void {
  if (state.edits.has(id)) setEdit(id, null);
}

function isDeleted(id: number): boolean {
  return state.messages.some((message) => message.id === id && message.deletedAt !== undefined);
}

/** The save of an edit is over, refused with `error` or taken. */
function saved(id: number, error: string | null): void {
  const edit = state.edits.get(id);
  if (edit) setEdit(id, { ...edit, saving: false, error });
}

/** Sends an edit. True when it was taken and its field may close. */
export async function saveEdit(id: number): Promise<boolean> {
  const mine = session;
  const edit = state.edits.get(id);
  if (!edit || edit.saving) return false;
  setEdit(id, { ...edit, saving: true, error: null });
  try {
    await change((room) => putChat(room, id, edit.draft));
    if (mine !== session) return false;
    saved(id, null);
    // Deleted while it was on its way: the text stays in the field until the user closes it.
    return !isDeleted(id);
  } catch (err) {
    if (mine === session) saved(id, chatProblem('Not saved', err));
    return false;
  }
}

export function setChatDraft(draft: string): void {
  publish({ draft });
}

/** Sends the draft, if there is one that can be sent and none is on its way. */
export async function sendChat(): Promise<void> {
  const mine = session;
  const { draft, sending } = state;
  if (mine.room === null || sending || !sendable(draft)) return;
  publish({ sending: true, sendError: null });
  try {
    const message = await postChat(mine.room, draft);
    if (mine !== session) return;
    receiveChat(message);
    publish({ sending: false, draft: '' });
  } catch (err) {
    if (mine === session) publish({ sending: false, sendError: chatProblem('Not sent', err) });
  }
}

export function getChat(): ChatState {
  return state;
}

/** The edit of one message, if it is being edited. */
export function useChatEdit(id: number): ChatEdit | undefined {
  return useSyncExternalStore(listeners.subscribe, () => state.edits.get(id));
}

export function useChat(): ChatState {
  return useSyncExternalStore(listeners.subscribe, getChat, getChat);
}
