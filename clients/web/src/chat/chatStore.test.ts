import { beforeEach, describe, expect, it } from 'vitest';
import { apiRequest, type RequestOptions } from '../api/client.ts';
import { deferred, json, mockApi } from '../test/mockApi.ts';
import type { ChatListing, ChatMessage } from './chatApi.ts';
import {
  enterChat,
  getChat,
  loadChat,
  receiveChat,
  receiveChatFrame,
  saveEdit,
  sendChat,
  setChatDraft,
  startEdit,
} from './chatStore.ts';

const ME = { id: 'u1', username: 'alice' };
const GAME = 'game:a';
const OTHER = 'game:b';
const ROOM = '/api/chat/games/game%3Aa/messages';

function message(id: number, text = `m${id}`, speaker = 'bob'): ChatMessage {
  return { id, revision: 1, speaker, text, sentAt: '2026-12-31T10:00:00Z' };
}

function deleted(id: number, revision = 2): ChatMessage {
  const { sentAt, speaker } = message(id);
  return { id, revision, speaker, sentAt, deletedAt: '2026-12-31T10:05:00Z' };
}

function listing(...ids: number[]): ChatListing {
  return { messages: ids.map((id) => message(id)) };
}

function request<T>(path: string, options?: Omit<RequestOptions, 'token'>): Promise<T> {
  return apiRequest<T>(path, options);
}

function ids() {
  return getChat().messages.map((each) => each.id);
}

function holdGet() {
  const answer = deferred<Response>();
  mockApi({ [`GET ${ROOM}`]: () => answer.promise });
  return (listed: ChatListing) => answer.resolve(json(200, listed));
}

beforeEach(() => enterChat(ME, GAME, request));

describe('merging what is loaded with what arrives', () => {
  it('keeps a frame that arrived while the GET ran', async () => {
    const answer = holdGet();
    const loading = loadChat();
    receiveChat(message(9));
    answer(listing(1, 2));
    await loading;
    expect(ids()).toEqual([1, 2, 9]);
  });

  it('does not undo a newer frame with an older copy from the GET', async () => {
    receiveChat(message(1));
    const answer = holdGet();
    const loading = loadChat();
    receiveChat({ ...message(1, 'edited'), revision: 2 });
    receiveChat(deleted(2));
    answer(listing(1, 2));
    await loading;
    expect(getChat().messages.map((each) => each.text)).toEqual(['edited', undefined]);
  });

  it('takes what changed while nobody listened, keeping what the GET no longer reaches', async () => {
    mockApi({
      [`GET ${ROOM}`]: [
        () => json(200, listing(1, 2, 3)),
        () => json(200, { messages: [message(2), deleted(3), message(4)] }),
      ],
    });
    await loadChat();
    await loadChat();
    expect(ids()).toEqual([1, 2, 3, 4]);
    expect(getChat().messages[2]).toEqual(deleted(3));
  });

  it('keeps ids in order and one of each, a lower one arriving late too', () => {
    [5, 7, 6, 7].forEach((id) => receiveChat(message(id)));
    expect(ids()).toEqual([5, 6, 7]);
  });

  it('ignores a lower revision that arrives late', () => {
    receiveChat(deleted(1, 3));
    receiveChat({ ...message(1, 'edited'), revision: 2 });
    expect(getChat().messages).toEqual([deleted(1, 3)]);
  });

  it('ignores an edit of a message older than any held, but not a new one', async () => {
    const answer = holdGet();
    const loading = loadChat();
    receiveChat(message(9));
    receiveChat({ ...message(1, 'edited'), revision: 2 });
    answer(listing(5, 6));
    await loading;
    receiveChat(deleted(2));
    receiveChat(message(3));
    expect(ids()).toEqual([3, 5, 6, 9]);
  });

  it('forgets the chat when another user signs in, and drops the answer asked for before', async () => {
    receiveChat(message(1));
    const answer = holdGet();
    const loading = loadChat();
    enterChat({ id: 'u2', username: 'carol' }, GAME, request);
    answer(listing(1, 2));
    await loading;
    expect(ids()).toEqual([]);
  });
});

describe('another game', () => {
  function hold(id: number, username = 'bob') {
    receiveChat(message(id, `m${id}`, username));
    setChatDraft('half typed');
    startEdit(id, `m${id}`);
  }

  it('shows nothing of the one before: messages, unsent text and open edit', () => {
    hold(1);
    enterChat(ME, OTHER, request);
    expect(getChat()).toMatchObject({ gameId: OTHER, messages: [], draft: '', status: 'idle' });
    expect(getChat().edits.size).toBe(0);
  });

  it('keeps all of it when the same game is entered again, as from another of its areas', () => {
    hold(1);
    enterChat(ME, GAME, request);
    expect(ids()).toEqual([1]);
    expect(getChat().draft).toBe('half typed');
    expect(getChat().edits.get(1)?.draft).toBe('m1');
  });

  it('drops the answers asked for in the one before, a load and a save', async () => {
    hold(1, 'alice');
    const loadAnswer = deferred<Response>();
    const saveAnswer = deferred<Response>();
    mockApi({
      [`GET ${ROOM}`]: () => loadAnswer.promise,
      [`PUT ${ROOM}/1`]: () => saveAnswer.promise,
    });
    const loading = loadChat();
    const saving = saveEdit(1);
    enterChat(ME, OTHER, request);
    loadAnswer.resolve(json(200, listing(1, 2)));
    saveAnswer.resolve(json(200, { ...message(1, 'm1', 'alice'), revision: 2 }));
    await loading;
    expect(await saving).toBe(false);
    expect(getChat()).toMatchObject({ messages: [], status: 'idle' });
    expect(getChat().edits.size).toBe(0);
  });

  it('ignores the frames of a game that is not the page’s', () => {
    receiveChatFrame(OTHER, message(1));
    receiveChatFrame(GAME, message(2));
    expect(ids()).toEqual([2]);
  });
});

describe('sending', () => {
  const mine = message(4, 'hello', 'alice');

  it.each(['frame first', 'answer first'])('shows one line with the %s', async (order) => {
    const answer = deferred<Response>();
    mockApi({ [`POST ${ROOM}`]: () => answer.promise });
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
    const api = mockApi({ [`POST ${ROOM}`]: () => json(201, mine) });
    setChatDraft('hello');
    await Promise.all([sendChat(), sendChat()]);
    expect(api.requests).toHaveLength(1);
  });

  it.each([
    [429, { 'Retry-After': '7' }, 'Not sent: too many messages. Try again in 7 s.'],
    [400, {}, 'Not sent: the server refused the text.'],
  ])('keeps the text after a %i and says why', async (status, headers, words) => {
    mockApi({ [`POST ${ROOM}`]: () => new Response(null, { status, headers }) });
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
    const api = mockApi({ [`POST ${ROOM}`]: () => json(201, mine) });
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
