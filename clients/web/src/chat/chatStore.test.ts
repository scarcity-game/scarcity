import { beforeEach, describe, expect, it } from 'vitest';
import { apiRequest, type RequestOptions } from '../api/client.ts';
import { deferred, json, mockApi } from '../test/mockApi.ts';
import type { ChatListing, ChatMessage } from './chatApi.ts';
import {
  forgetChat,
  getChat,
  loadChat,
  receiveChat,
  sendChat,
  setChatDraft,
  signInChat,
} from './chatStore.ts';

const ME = { id: 'u1', username: 'alice' };

function message(id: number, text = `m${id}`, username = 'bob'): ChatMessage {
  return { id, username, text, sentAt: '2026-12-31T10:00:00Z' };
}

function listing(...ids: number[]): ChatListing {
  return { messages: ids.map((id) => message(id)), mayDelete: false };
}

function request<T>(path: string, options?: Omit<RequestOptions, 'token'>): Promise<T> {
  return apiRequest<T>(path, options);
}

function ids() {
  return getChat().messages.map((each) => each.id);
}

function holdGet() {
  const answer = deferred<Response>();
  mockApi({ 'GET /api/chat/messages': () => answer.promise });
  return (listed: ChatListing) => answer.resolve(json(200, listed));
}

beforeEach(() => signInChat(ME, request));

describe('merging what is loaded with what arrives', () => {
  it('keeps a frame that arrived while the GET ran', async () => {
    const answer = holdGet();
    const loading = loadChat();
    receiveChat(message(9));
    answer(listing(1, 2));
    await loading;
    expect(ids()).toEqual([1, 2, 9]);
  });

  it('does not undo a delete that arrived while the GET ran', async () => {
    const answer = holdGet();
    const loading = loadChat();
    forgetChat(2);
    answer(listing(1, 2, 3));
    await loading;
    expect(ids()).toEqual([1, 3]);
  });

  it('after a reconnect replaces all from the oldest returned id up, keeping what is older', async () => {
    mockApi({
      'GET /api/chat/messages': [() => json(200, listing(1, 2, 3)), () => json(200, listing(2, 4))],
    });
    await loadChat();
    await loadChat();
    // 3 was deleted while nobody listened; 1 is older than the answer reaches.
    expect(ids()).toEqual([1, 2, 4]);
  });

  it('holds nothing of an emptied room', async () => {
    mockApi({
      'GET /api/chat/messages': [() => json(200, listing(1)), () => json(200, listing())],
    });
    await loadChat();
    await loadChat();
    expect(ids()).toEqual([]);
  });

  it('keeps ids in order and one of each, a lower one arriving late too', () => {
    [5, 7, 6, 7].forEach((id) => receiveChat(message(id)));
    expect(ids()).toEqual([5, 6, 7]);
  });

  it('forgets the chat when another user signs in, and drops the answer asked for before', async () => {
    receiveChat(message(1));
    const answer = holdGet();
    const loading = loadChat();
    signInChat({ id: 'u2', username: 'carol' }, request);
    answer(listing(1, 2));
    await loading;
    expect(ids()).toEqual([]);
  });
});

describe('sending', () => {
  const mine = message(4, 'hello', 'alice');

  it.each(['frame first', 'answer first'])('shows one line with the %s', async (order) => {
    const answer = deferred<Response>();
    mockApi({ 'POST /api/chat/messages': () => answer.promise });
    setChatDraft('hello');
    const sending = sendChat();
    if (order === 'frame first') receiveChat(mine);
    answer.resolve(json(201, mine));
    await sending;
    receiveChat(mine);
    expect(ids()).toEqual([4]);
    expect(getChat().draft).toBe('');
  });

  it('posts once however often it is asked while on its way', async () => {
    const api = mockApi({ 'POST /api/chat/messages': () => json(201, mine) });
    setChatDraft('hello');
    await Promise.all([sendChat(), sendChat()]);
    expect(api.requests).toHaveLength(1);
  });

  it.each([
    [429, { 'Retry-After': '7' }, 'Not sent: too many messages. Try again in 7 s.'],
    [400, {}, 'Not sent: the server refused the text.'],
  ])('keeps the text after a %i and says why', async (status, headers, words) => {
    mockApi({ 'POST /api/chat/messages': () => new Response(null, { status, headers }) });
    setChatDraft('hello');
    await sendChat();
    expect(getChat()).toMatchObject({ draft: 'hello', sendError: words, sending: false });
  });

  it('keeps the text when the server can not be reached', async () => {
    mockApi({});
    setChatDraft('hello');
    await sendChat();
    expect(getChat().draft).toBe('hello');
    expect(getChat().sendError).toMatch(/^Not sent: Could not reach the server/);
  });

  it('counts code points: 500 emoji are sent, 501 are not, and blanks never', async () => {
    const api = mockApi({ 'POST /api/chat/messages': () => json(201, mine) });
    for (const draft of ['   ', '🐀'.repeat(501)]) {
      setChatDraft(draft);
      await sendChat();
    }
    expect(api.requests).toHaveLength(0);
    setChatDraft(`  ${'🐀'.repeat(500)}  `);
    await sendChat();
    expect(api.requests).toHaveLength(1);
  });
});
