// The chat room as this page knows it (docs/chat.md): kept in memory for the session, across areas,
// and emptied when another user signs in. Filled by GET after every `ready` of the live socket, then
// by its `chat` and `chat-deleted` frames. It is no part of the area's log, and no replay touches it.
import { useSyncExternalStore } from 'react';
import { errorMessage } from '../api/client.ts';
import type { User } from '../api/auth.ts';
import { Listeners } from '../listeners.ts';
import type { Request } from '../resources/worldApi.ts';
import { deleteChat, fetchChat, postChat, type ChatListing, type ChatMessage } from './chatApi.ts';
import { mergeListing, withMessage } from './merge.ts';
import { sendProblem, textProblem } from './problems.ts';
import { markSeenAtLoad } from './seen.ts';

/** `idle`: the socket hasn't been ready yet, so nothing was asked. */
export type ChatStatus = 'idle' | 'loading' | 'loaded' | 'failed';

export interface ChatState {
  /** Whose chat this is; null before anyone opened an area. */
  userId: string | null;
  username: string | null;
  /** In order of id. */
  messages: readonly ChatMessage[];
  mayDelete: boolean;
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
  mayDelete: false,
  status: 'idle',
  loadError: null,
  draft: '',
  sending: false,
  sendError: null,
};

/** What is one user's: an answer to a request made for another one is dropped. */
interface Session {
  request: Request | null;
  /** Ids are never used again, so what was deleted once stays away, whoever still brings it. */
  deleted: Set<number>;
  /** The ids that arrived since the newest GET was sent; null while none runs. */
  arrived: Set<number> | null;
}

function newSession(): Session {
  return { request: null, deleted: new Set(), arrived: null };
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

function loaded(listing: ChatListing, arrived: ReadonlySet<number>): void {
  publish({
    messages: mergeListing(state.messages, listing.messages, arrived, session.deleted),
    mayDelete: listing.mayDelete,
    status: 'loaded',
    loadError: null,
  });
  if (state.userId !== null) markSeenAtLoad(state.userId, listing.messages.at(-1)?.id ?? 0);
}

/** Whether the load gathering `arrived` still counts: a newer one, or another user, makes it worthless. */
function isNewest(mine: Session, arrived: Set<number>): boolean {
  return mine === session && mine.arrived === arrived;
}

/** Loads the room; after every `ready` frame, and when the player tries again. */
export async function loadChat(): Promise<void> {
  const mine = session;
  if (mine.request === null) return;
  const arrived = new Set<number>();
  mine.arrived = arrived;
  publish({ status: 'loading', loadError: null });
  try {
    const listing = await fetchChat(mine.request);
    if (!isNewest(mine, arrived)) return;
    mine.arrived = null;
    loaded(listing, arrived);
  } catch (err) {
    if (!isNewest(mine, arrived)) return;
    mine.arrived = null;
    publish({ status: 'failed', loadError: errorMessage(err) });
  }
}

/** A message from a frame, or the answer to one's own: whichever is first, there is one line. */
export function receiveChat(message: ChatMessage): void {
  if (session.deleted.has(message.id)) return;
  session.arrived?.add(message.id);
  const messages = withMessage(state.messages, message);
  if (messages !== state.messages) publish({ messages });
}

export function forgetChat(id: number): void {
  session.deleted.add(id);
  publish({ messages: state.messages.filter((message) => message.id !== id) });
}

/** Deletes a message for everyone; rejects when it can't. */
export async function removeChat(id: number): Promise<void> {
  const mine = session;
  if (mine.request === null) return;
  await deleteChat(mine.request, id);
  if (mine === session) forgetChat(id);
}

export function setChatDraft(draft: string): void {
  publish({ draft });
}

/** Sends the draft, if there is one that can be sent and none is on its way. */
export async function sendChat(): Promise<void> {
  const mine = session;
  const { draft, sending } = state;
  if (mine.request === null || sending || draft.trim() === '' || textProblem(draft)) return;
  publish({ sending: true, sendError: null });
  try {
    const message = await postChat(mine.request, draft);
    if (mine !== session) return;
    receiveChat(message);
    publish({ sending: false, draft: '' });
  } catch (err) {
    if (mine === session) publish({ sending: false, sendError: sendProblem(err) });
  }
}

export function getChat(): ChatState {
  return state;
}

export function useChat(): ChatState {
  return useSyncExternalStore(listeners.subscribe, getChat, getChat);
}
