import { act, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { apiRequest } from '../api/client.ts';
import type { ChatMessage } from '../chat/chatApi.ts';
import { enterChat } from '../chat/chatStore.ts';
import { ALICE, json } from '../test/mockApi.ts';
import { fakePopup } from '../test/fakePopup.ts';
import { renderAt } from '../test/renderAt.tsx';
import { StubWebSocket } from '../test/stubWebSocket.ts';
import { openMap, stubSocket, walkWorld } from '../test/walkWorld.ts';

beforeEach(stubSocket);
afterEach(() => vi.unstubAllGlobals());

const GAME = 'game:00000000-0000-4000-8000-000000000001';
const AREA = 'area:00000000-0000-4000-8000-000000000002';
const ROOM = `/api/chat/games/${encodeURIComponent(GAME)}/messages`;
const SUBSCRIBED = { type: 'subscribed', area: AREA };

function message(id: number, speaker: string, text: string): ChatMessage {
  return { id, revision: 1, speaker, text, sentAt: '2026-12-31T10:00:00Z' };
}

function deleted(id: number, speaker: string): ChatMessage {
  const { sentAt } = message(id, speaker, '');
  return { id, revision: 2, speaker, sentAt, deletedAt: '2026-12-31T10:05:00Z' };
}

const HISTORY = [
  message(1, 'bob', '<b>bold</b> <img src=x onerror=alert(1)>'),
  message(2, ALICE.username, 'hi'),
];

/** What the chat's API answers to all but the GET of the room; a test may replace one. */
type Answers = Record<string, () => Response | Promise<Response>>;

const WRITTEN = '2026-12-31T10:00:00Z';

/** The area, with a chat room of `messages` behind the world's API. */
async function openChat(messages = HISTORY, answers: Answers = {}) {
  const world = walkWorld();
  const calls: string[] = [];
  const worldFetch = globalThis.fetch;
  vi.stubGlobal('fetch', (path: string, init: RequestInit = {}) => {
    if (!path.startsWith('/api/chat/')) return worldFetch(path, init);
    const call = `${init.method} ${path}`;
    calls.push(call);
    return Promise.resolve(answers[call]?.() ?? json(200, { messages }));
  });
  const page = await openMap();
  receive({ type: 'ready' });
  receive(SUBSCRIBED);
  await waitFor(() => expect(calls).toContain(`GET ${ROOM}`));
  return { world, calls, unmount: page.unmount };
}

function receive(frame: Record<string, unknown>) {
  act(() => StubWebSocket.last.receive(frame));
}

/** Long enough for a key's step to have been posted, if it was going to be. */
function settle() {
  return act(() => new Promise((resolve) => setTimeout(resolve, 80)));
}

function chatButton() {
  return screen.getByRole('button', { name: /^Chat( \(\d+\))?$/ });
}

function showChat() {
  fireEvent.click(chatButton());
}

function chatWindow() {
  return screen.queryByRole('region', { name: 'Chat' });
}

function lines() {
  return Array.from(document.querySelectorAll('.chat-line'));
}

/** Neither an edit of what was seen nor a message deleted unseen is new. */
function sayNothingNew() {
  receive({ type: 'chat', game: GAME, message: { ...message(1, 'bob', 'x'), revision: 2 } });
  receive({ type: 'chat', game: GAME, message: message(6, 'carol', 'oops') });
  receive({ type: 'chat', game: GAME, message: deleted(6, 'carol') });
}

describe('the chat window', () => {
  it('shows markup as text, and offers Edit and Delete on own lines only', async () => {
    await openChat();
    showChat();
    await waitFor(() => expect(lines()).toHaveLength(2));
    expect(lines()[0]).toHaveTextContent('<b>bold</b> <img src=x onerror=alert(1)>');
    expect(lines()[0]!.querySelector('b, img')).toBeNull();
    expect(within(lines()[0] as HTMLElement).queryByRole('button')).not.toBeInTheDocument();
    expect(lines()[1]).toHaveTextContent(`${ALICE.username} (you)`);
    expect(
      within(lines()[1] as HTMLElement).getByRole('button', { name: 'Edit' }),
    ).toBeInTheDocument();
    expect(
      within(lines()[1] as HTMLElement).getByRole('button', { name: 'Delete' }),
    ).toBeInTheDocument();
  });

  it('deletes after a question, and leaves the line saying so', async () => {
    const { calls } = await openChat(HISTORY, {
      [`DELETE ${ROOM}/2`]: () => json(200, deleted(2, ALICE.username)),
    });
    showChat();
    fireEvent.click(await screen.findByRole('button', { name: 'Delete' }));
    expect(screen.getByRole('group', { name: 'Delete this message' })).toHaveTextContent(
      'stays readable',
    );
    expect(calls).not.toContain(`DELETE ${ROOM}/2`);
    fireEvent.click(screen.getByRole('button', { name: 'Delete' }));
    expect(await screen.findByRole('button', { name: 'message deleted' })).toBeInTheDocument();
    expect(lines()[1]).not.toHaveTextContent('hi');
    expect(screen.queryByRole('button', { name: 'Edit' })).not.toBeInTheDocument();
  });

  it('shows the history of another user’s message until clicked again', async () => {
    const { calls } = await openChat([{ ...message(1, 'bob', 'new'), editedAt: WRITTEN }], {
      [`GET ${ROOM}/1/history`]: () =>
        json(200, { revisions: [{ revision: 1, text: '<i>old</i>', writtenAt: WRITTEN }] }),
    });
    showChat();
    const mark = await screen.findByRole('button', { name: 'edited' });
    expect(calls).not.toContain(`GET ${ROOM}/1/history`);
    fireEvent.click(mark);
    const history = await screen.findByRole('list', { name: 'History of this message' });
    expect(history).toHaveTextContent('<i>old</i>');
    expect(history.querySelector('i')).toBeNull();
    fireEvent.click(mark);
    expect(screen.queryByRole('list', { name: /History/ })).not.toBeInTheDocument();
  });

  it('loads an open history again when the message changes', async () => {
    const answer: { deletedAt?: string } = {};
    await openChat([{ ...message(1, 'bob', 'new'), editedAt: WRITTEN }], {
      [`GET ${ROOM}/1/history`]: () =>
        json(200, { revisions: [{ revision: 1, text: 'old', writtenAt: WRITTEN }], ...answer }),
    });
    showChat();
    fireEvent.click(await screen.findByRole('button', { name: 'edited' }));
    const history = await screen.findByRole('list', { name: 'History of this message' });
    answer.deletedAt = WRITTEN;
    receive({ type: 'chat', game: GAME, message: deleted(1, 'bob') });
    await waitFor(() => expect(history).toHaveTextContent(/\d\d:\d\d deleted/));
  });

  it('says when a history can not be loaded, and tries again', async () => {
    let up = false;
    await openChat([deleted(1, 'bob')], {
      [`GET ${ROOM}/1/history`]: () =>
        up
          ? json(200, { revisions: [{ revision: 1, text: 'gone', writtenAt: WRITTEN }] })
          : json(503, {}),
    });
    showChat();
    fireEvent.click(await screen.findByRole('button', { name: 'message deleted' }));
    expect(await screen.findByText(/History not loaded/)).toBeInTheDocument();
    up = true;
    fireEvent.click(screen.getByRole('button', { name: 'Try again' }));
    expect(await screen.findByText('gone')).toBeInTheDocument();
  });

  it('adds and changes lines as the frames say', async () => {
    await openChat();
    showChat();
    receive({ type: 'chat', game: GAME, message: message(3, 'carol', 'yo') });
    await waitFor(() => expect(lines()).toHaveLength(3));
    receive({ type: 'chat', game: GAME, message: deleted(1, 'bob') });
    expect(lines()).toHaveLength(3);
    expect(lines()[0]).toHaveTextContent('message deleted');
  });

  it('opens by its button or key with the cursor in the field, which the key stays out of', async () => {
    await openChat();
    expect(chatWindow()).not.toBeInTheDocument();
    showChat();
    const field = screen.getByRole('textbox', { name: 'Chat message' });
    expect(field).toHaveFocus();
    showChat();
    expect(chatWindow()).not.toBeInTheDocument();
    // A key that isn't handled would be typed into the field that has the focus by then.
    expect(fireEvent.keyDown(document.body, { key: '7' })).toBe(false);
    expect(screen.getByRole('textbox', { name: 'Chat message' })).toHaveFocus();
    expect(screen.getByRole('textbox', { name: 'Chat message' })).toHaveValue('');
  });

  it('closes on Escape outside a field', async () => {
    await openChat();
    showChat();
    fireEvent.keyDown(screen.getByRole('textbox', { name: 'Chat message' }), { key: 'Escape' });
    expect(chatWindow()).toBeInTheDocument();
    fireEvent.keyDown(document.body, { key: 'Escape' });
    expect(chatWindow()).not.toBeInTheDocument();
  });

  it('counts on its button what others said since it was looked at', async () => {
    await openChat();
    await waitFor(() => expect(window.localStorage.length).toBeGreaterThan(0));
    expect(chatButton()).toHaveAccessibleName('Chat');
    receive({ type: 'chat', game: GAME, message: message(3, 'bob', 'there?') });
    receive({
      type: 'chat',
      game: GAME,
      message: message(4, ALICE.username, 'from my other window'),
    });
    receive({ type: 'chat', game: GAME, message: message(5, 'carol', 'hello') });
    // Neither an edit of what was seen nor a message deleted unseen is new.
    sayNothingNew();
    expect(chatButton()).toHaveAccessibleName('Chat (2)');
    showChat();
    expect(chatButton()).toHaveAccessibleName('Chat');
    receive({ type: 'chat', game: GAME, message: message(7, 'bob', 'again') });
    expect(chatButton()).toHaveAccessibleName('Chat');
    expect(window.localStorage.getItem('scarcity.chatSeen.v1')).toBe(
      JSON.stringify([[`${ALICE.id} ${GAME}`, 7]]),
    );
  });

  it('counts what arrives while the user reads further up, until its end is in sight', async () => {
    await openChat();
    showChat();
    const list = document.querySelector('.chat-scroll')!;
    Object.defineProperty(list, 'scrollHeight', { value: 500 });
    Object.defineProperty(list, 'clientHeight', { value: 100 });
    list.scrollTop = 0;
    fireEvent.scroll(list);
    receive({ type: 'chat', game: GAME, message: message(3, 'bob', 'there?') });
    expect(chatButton()).toHaveAccessibleName('Chat (1)');
    list.scrollTop = 400;
    fireEvent.scroll(list);
    expect(chatButton()).toHaveAccessibleName('Chat');
  });

  it('takes no game key from a browser window of its own', async () => {
    const popup = fakePopup();
    const { world } = await openChat();
    showChat();
    fireEvent.click(screen.getByRole('button', { name: 'Chat in its own browser window' }));
    expect(chatWindow()).not.toBeInTheDocument();
    const inPopup = within(popup.document.body);
    const field = inPopup.getByLabelText('Chat message');
    for (const target of [field, popup.document.body]) {
      // The popup's document has no window of its own here, which `fireEvent` insists on.
      for (const key of ['ArrowUp', '6', '7', 's']) {
        act(() => void target.dispatchEvent(new KeyboardEvent('keydown', { key, bubbles: true })));
      }
    }
    await settle();
    expect(world.steps).toHaveLength(0);
    expect(world.otherActions).toHaveLength(0);
    expect(inPopup.getByLabelText('Chat message')).toBe(field);
  });

  it('says so when it can not be loaded, and tries again', async () => {
    walkWorld();
    const worldFetch = globalThis.fetch;
    let up = false;
    vi.stubGlobal('fetch', (path: string, init?: RequestInit) => {
      if (!path.startsWith('/api/chat/')) return worldFetch(path, init);
      return Promise.resolve(up ? json(200, { messages: HISTORY }) : json(503, {}));
    });
    await openMap();
    receive({ type: 'ready' });
    receive(SUBSCRIBED);
    showChat();
    expect(await screen.findByText(/Chat could not be loaded/)).toBeInTheDocument();
    up = true;
    fireEvent.click(screen.getByRole('button', { name: 'Try again' }));
    await waitFor(() => expect(lines()).toHaveLength(2));
  });
});

describe('the room of the page’s game', () => {
  it('ignores a frame of another game', async () => {
    await openChat();
    showChat();
    receive({ type: 'chat', game: 'game:elsewhere', message: message(3, 'carol', 'yo') });
    receive({ type: 'chat', game: GAME, message: message(4, 'carol', 'here') });
    await waitFor(() => expect(lines()).toHaveLength(3));
    expect(lines()[2]).toHaveTextContent('here');
  });

  it('is another one on the page of another game', async () => {
    const { calls, unmount } = await openChat();
    showChat();
    fireEvent.change(screen.getByRole('textbox', { name: 'Chat message' }), {
      target: { value: 'for the first game' },
    });
    unmount();
    const other = '00000000-0000-4000-8000-000000000099';
    renderAt(`/games/${other}/areas/${AREA.slice('area:'.length)}`);
    await screen.findByRole('heading', { level: 1, name: 'Dungeon' });
    showChat();
    expect(lines()).toHaveLength(0);
    expect(screen.getByRole('textbox', { name: 'Chat message' })).toHaveValue('');
    act(() => StubWebSocket.last.open());
    receive({ type: 'ready' });
    receive(SUBSCRIBED);
    const room = `/api/chat/games/${encodeURIComponent(`game:${other}`)}/messages`;
    await waitFor(() => expect(calls).toContain(`GET ${room}`));
  });
});

describe('the chat field', () => {
  it('keeps its keys from the game, and Escape leaves it without closing the window', async () => {
    const { world } = await openChat();
    showChat();
    const field = screen.getByRole('textbox', { name: 'Chat message' });
    field.focus();
    // Arrows step; 6 is the Log button's key; Tab and letters are commands' keys.
    for (const key of ['ArrowUp', 'ArrowLeft', '6', '1', 's', 'Tab', ' ']) {
      fireEvent.keyDown(field, { key });
    }
    fireEvent.keyDown(field, { key: 'Escape' });
    expect(field).not.toHaveFocus();
    expect(chatWindow()).toBeInTheDocument();
    await settle();
    expect(world.steps).toHaveLength(0);
    expect(world.otherActions).toHaveLength(0);
  });

  it('sends on Enter, but not on the Enter that ends an IME composition', async () => {
    const { calls } = await openChat();
    showChat();
    const field = screen.getByRole('textbox', { name: 'Chat message' });
    fireEvent.change(field, { target: { value: 'にほん' } });
    fireEvent.keyDown(field, { key: 'Enter', isComposing: true });
    fireEvent.keyDown(field, { key: 'Enter', keyCode: 229 });
    expect(calls).not.toContain(`POST ${ROOM}`);
    fireEvent.keyDown(field, { key: 'Enter' });
    expect(calls).toContain(`POST ${ROOM}`);
  });

  it('says why a text is too long', async () => {
    await openChat();
    showChat();
    const field = screen.getByRole('textbox', { name: 'Chat message' });
    fireEvent.change(field, { target: { value: '🐀'.repeat(501) } });
    expect(screen.getByText('Too long: 501 of 500 characters.')).toBeInTheDocument();
  });
});

/** The own line says it was deleted, and the field is still there with what was typed. */
function expectKept(field: HTMLElement) {
  expect(lines()[1]).toHaveTextContent('message deleted');
  expect(field).toHaveFocus();
  expect(field).toHaveValue('half typ');
}

describe('editing a message', () => {
  const PUT = `PUT ${ROOM}/2`;
  const edited = { ...message(2, ALICE.username, 'hello'), revision: 2, editedAt: WRITTEN };

  async function startEdit(answers: Answers = {}) {
    const chat = await openChat(HISTORY, answers);
    showChat();
    fireEvent.click(await screen.findByRole('button', { name: 'Edit' }));
    const field = screen.getByRole('textbox', { name: 'Edit message' });
    expect(field).toHaveFocus();
    expect(field).toHaveValue('hi');
    function type(value: string) {
      fireEvent.change(field, { target: { value } });
    }
    function press(key: string) {
      fireEvent.keyDown(field, { key });
    }
    return { ...chat, field, type, press };
  }

  function puts(calls: string[]) {
    return calls.filter((call) => call === PUT);
  }

  it('saves once on Enter and gives the focus back to Edit', async () => {
    const { calls, type, press } = await startEdit({ [PUT]: () => json(200, edited) });
    type('hello');
    press('Enter');
    press('Enter');
    expect(await screen.findByRole('button', { name: 'edited' })).toBeInTheDocument();
    expect(puts(calls)).toHaveLength(1);
    expect(lines()[1]).toHaveTextContent('hello');
    expect(screen.getByRole('button', { name: 'Edit' })).toHaveFocus();
  });

  it('asks nothing for the same text, a blank one, one too long, or after Escape', async () => {
    const { calls, field, type, press } = await startEdit();
    type('  ');
    press('Enter');
    type('a'.repeat(501));
    press('Enter');
    expect(screen.getByText('Too long: 501 of 500 characters.')).toBeInTheDocument();
    fireEvent.keyDown(field, { key: 'Enter', keyCode: 229 });
    press('Escape');
    expect(screen.queryByRole('textbox', { name: 'Edit message' })).not.toBeInTheDocument();
    expect(chatWindow()).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Edit' }));
    fireEvent.keyDown(screen.getByRole('textbox', { name: 'Edit message' }), { key: 'Enter' });
    expect(screen.queryByRole('textbox', { name: 'Edit message' })).not.toBeInTheDocument();
    expect(puts(calls)).toHaveLength(0);
  });

  it.each([
    [429, 'Not saved: too many messages. Try again in 7 s.'],
    [409, 'Not saved: the message was deleted meanwhile.'],
    [403, 'Not saved: it is not your message.'],
    [404, 'Not saved: the message is gone.'],
  ])('keeps the field and its text after a %i and says why', async (status, words) => {
    function refuse() {
      return new Response(null, { status, headers: { 'Retry-After': '7' } });
    }
    const { field, type, press } = await startEdit({ [PUT]: refuse });
    type('hello');
    press('Enter');
    expect(await screen.findByText(words)).toBeInTheDocument();
    expect(field).toHaveValue('hello');
  });

  it('keeps the field and the keys when the message is deleted elsewhere', async () => {
    const { world, calls, field, type, press } = await startEdit();
    type('half typ');
    receive({ type: 'chat', game: GAME, message: message(3, 'bob', 'yo') });
    receive({ type: 'chat', game: GAME, message: { ...edited, text: 'from my other tab' } });
    expect(screen.getByRole('textbox', { name: 'Edit message' })).toBe(field);
    expect(field).toHaveValue('half typ');
    receive({ type: 'chat', game: GAME, message: { ...deleted(2, ALICE.username), revision: 3 } });
    expectKept(field);
    press('Enter');
    press('ArrowUp');
    await settle();
    expect(puts(calls)).toHaveLength(0);
    expect(world.steps).toHaveLength(0);
    press('Escape');
    expect(field).not.toBeInTheDocument();
  });

  it('holds the keys when the field is taken away, until the player clicks', async () => {
    const { world, field } = await startEdit();
    act(() => enterChat({ id: 'u2', username: 'carol' }, GAME, apiRequest));
    await act(async () => {});
    expect(field).not.toBeInTheDocument();
    expect(screen.getByText(/Keys are off/)).toBeInTheDocument();
    fireEvent.keyDown(document.body, { key: 'ArrowUp' });
    await settle();
    expect(world.steps).toHaveLength(0);
    fireEvent.pointerDown(document.body);
    expect(screen.queryByText(/Keys are off/)).not.toBeInTheDocument();
    fireEvent.keyDown(document.body, { key: 'ArrowUp' });
    await waitFor(() => expect(world.steps).toHaveLength(1));
  });

  it('leaves the composer in place and focused when the room reloads or the user changes', async () => {
    await openChat();
    showChat();
    const composer = screen.getByRole('textbox', { name: 'Chat message' });
    composer.focus();
    receive(SUBSCRIBED);
    act(() => enterChat({ id: 'u2', username: 'carol' }, GAME, apiRequest));
    await act(async () => {});
    expect(screen.getByRole('textbox', { name: 'Chat message' })).toBe(composer);
    expect(composer).toHaveFocus();
  });
});
