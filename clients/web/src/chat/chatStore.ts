// The chat room as this page knows it (docs/chat.md): kept in memory for the session, across areas,
// and emptied when another user signs in. Filled by GET after every `ready` of the live socket, then
// by its `chat` frames. It is no part of the area's log, and no replay touches it.
import { useSyncExternalStore } from 'react';
import { errorMessage } from '../api/client.ts';
import type { User } from '../api/auth.ts';
import { Listeners } from '../listeners.ts';
import type { Request } from '../resources/worldApi.ts';
import {
  deleteChat,
  fetchChat,
  postChat,
  putChat,
  type ChatListing,
  type ChatMessage,
} from './chatApi.ts';
import { merged } from './merge.ts';
import { chatProblem, sendable } from './problems.ts';
import { markSeenAtLoad } from './seen.ts';

/** `idle`: the socket hasn't been ready yet, so nothing was asked. */
export type ChatStatus = 'idle' | 'loading' | 'loaded' | 'failed';

export interface ChatState {
  /** Whose chat this is; null before anyone opened an area. */
  userId: string | null;
  username: string | null;
  /** In order of id. */
  messages: readonly ChatMessage[];
  status: ChatStatus;
  loadError: string | null;
  /** What is in the text field; it stays there until it was sent. */
  draft: string;
  sending: boolean;
  sendError: string | null;
}

const EMPTY: ChatState = {
  userId: null,
  username: null,
  messages: [],
  status: 'idle',
  loadError: null,
  draft: '',
  sending: false,
  sendError: null,
};

/** What is one user's: an answer to a request made for another one is dropped. */
interface Session {
  request: Request | null;
  /** The newest GET: only its outcome says whether the room is loaded. */
  load: number;
}

function newSession(): Session {
  return { request: null, load: 0 };
}

let session = newSession();
let state = EMPTY;
const listeners = new Listeners();

function publish(change: Partial<ChatState>): void {
  state = { ...state, ...change };
  listeners.notify();
}

/** Makes the chat `user`'s, asked for with `request`. Another user's is forgotten. */
export function signInChat(user: Pick<User, 'id' | 'username'>, request: Request): void {
  if (user.id !== state.userId) {
    session = newSession();
    publish({ ...EMPTY, userId: user.id, username: user.username });
  }
  session.request = request;
}

/** Empties the store (tests only). */
export function clearChat(): void {
  session = newSession();
  publish(EMPTY);
}

/** A message from a frame or an answer: whichever is first, there is one line. */
export function receiveChat(message: ChatMessage): void {
  const messages = merged(state.messages, [message]);
  if (messages !== state.messages) publish({ messages });
}

function loaded(listing: ChatListing): void {
  publish({
    messages: merged(state.messages, listing.messages),
    status: 'loaded',
    loadError: null,
  });
  if (state.userId !== null) markSeenAtLoad(state.userId, listing.messages.at(-1)?.id ?? 0);
}

/** Loads the room; after every `ready` frame, and when the player tries again. */
export async function loadChat(): Promise<void> {
  const mine = session;
  if (mine.request === null) return;
  const load = ++mine.load;
  publish({ status: 'loading', loadError: null });
  try {
    const listing = await fetchChat(mine.request);
    if (mine === session && load === mine.load) loaded(listing);
  } catch (err) {
    if (mine === session && load === mine.load) {
      publish({ status: 'failed', loadError: errorMessage(err) });
    }
  }
}

/** Makes a change to a message and takes the answer; rejects when it can't. */
async function change(call: (request: Request) => Promise<ChatMessage>): Promise<void> {
  const mine = session;
  if (mine.request === null) return;
  const message = await call(mine.request);
  if (mine === session) receiveChat(message);
}

export function editChat(id: number, text: string): Promise<void> {
  return change((request) => putChat(request, id, text));
}

/** Deletes one's own message; its history stays. */
export function removeChat(id: number): Promise<void> {
  return change((request) => deleteChat(request, id));
}

export function setChatDraft(draft: string): void {
  publish({ draft });
}

/** Sends the draft, if there is one that can be sent and none is on its way. */
export async function sendChat(): Promise<void> {
  const mine = session;
  const { draft, sending } = state;
  if (mine.request === null || sending || !sendable(draft)) return;
  publish({ sending: true, sendError: null });
  try {
    const message = await postChat(mine.request, draft);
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

export function useChat(): ChatState {
  return useSyncExternalStore(listeners.subscribe, getChat, getChat);
}
