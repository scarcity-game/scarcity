import { act, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { ChatMessage } from '../chat/chatApi.ts';
import { ALICE, json } from '../test/mockApi.ts';
import { StubWebSocket } from '../test/stubWebSocket.ts';
import { openMap, stubSocket, walkWorld } from '../test/walkWorld.ts';

beforeEach(stubSocket);
afterEach(() => vi.unstubAllGlobals());

function message(id: number, username: string, text: string): ChatMessage {
  return { id, username, text, sentAt: '2026-12-31T10:00:00Z' };
}

const HISTORY = [
  message(1, 'bob', '<b>bold</b> <img src=x onerror=alert(1)>'),
  message(2, ALICE.username, 'hi'),
];

/** The area, with a chat room of `messages` behind the world's API. */
async function openChat(messages = HISTORY, mayDelete = false) {
  const world = walkWorld();
  const calls: string[] = [];
  const worldFetch = globalThis.fetch;
  vi.stubGlobal('fetch', (path: string, init: RequestInit = {}) => {
    if (!path.startsWith('/api/chat/')) return worldFetch(path, init);
    calls.push(`${init.method} ${path}`);
    if (init.method === 'DELETE') return Promise.resolve(new Response(null, { status: 204 }));
    return Promise.resolve(json(200, { messages, mayDelete }));
  });
  await openMap();
  receive({ type: 'ready' });
  await waitFor(() => expect(calls).toContain('GET /api/chat/messages'));
  return { world, calls };
}

function receive(frame: Record<string, unknown>) {
  act(() => StubWebSocket.last.receive(frame));
}

function openOoc() {
  fireEvent.click(screen.getByRole('button', { name: 'Expand Log' }));
  fireEvent.click(screen.getByRole('tab', { name: /^OOC/ }));
}

function lines() {
  return Array.from(document.querySelectorAll('.chat-line'));
}

describe('the OOC tab', () => {
  it('shows markup as text, marks own lines, and offers no delete', async () => {
    await openChat();
    openOoc();
    await waitFor(() => expect(lines()).toHaveLength(2));
    expect(lines()[0]).toHaveTextContent('<b>bold</b> <img src=x onerror=alert(1)>');
    expect(lines()[0]!.querySelector('b, img')).toBeNull();
    expect(lines()[1]).toHaveTextContent(`${ALICE.username} (you)`);
    expect(screen.queryByRole('button', { name: /Delete message/ })).not.toBeInTheDocument();
  });

  it('deletes after a confirmation, for who may', async () => {
    const { calls } = await openChat(HISTORY, true);
    openOoc();
    fireEvent.click(await screen.findByRole('button', { name: 'Delete message from bob' }));
    expect(calls).not.toContain('DELETE /api/chat/messages/1');
    fireEvent.click(screen.getByRole('button', { name: 'Delete' }));
    await waitFor(() => expect(lines()).toHaveLength(1));
    expect(calls).toContain('DELETE /api/chat/messages/1');
  });

  it('adds and removes lines as the frames say', async () => {
    await openChat();
    openOoc();
    receive({ type: 'chat', message: message(3, 'carol', 'yo') });
    await waitFor(() => expect(lines()).toHaveLength(3));
    receive({ type: 'chat-deleted', id: 1 });
    expect(lines()).toHaveLength(2);
  });

  it('counts what others said since it was looked at, and opens from the small log', async () => {
    await openChat();
    await waitFor(() => expect(window.localStorage.length).toBeGreaterThan(0));
    expect(screen.queryByRole('button', { name: /new in OOC/ })).not.toBeInTheDocument();
    receive({ type: 'chat', message: message(3, 'bob', 'there?') });
    receive({ type: 'chat', message: message(4, ALICE.username, 'from my other window') });
    receive({ type: 'chat', message: message(5, 'carol', 'hello') });
    fireEvent.click(screen.getByRole('button', { name: '2 new in OOC' }));
    expect(screen.getByRole('tab', { name: 'OOC' })).toHaveAttribute('aria-selected', 'true');
    fireEvent.click(screen.getByRole('tab', { name: 'Narrative' }));
    expect(screen.getByRole('tab', { name: 'OOC' })).toBeInTheDocument();
    receive({ type: 'chat', message: message(6, 'bob', 'again') });
    const tab = screen.getByRole('tab', { name: /OOC/ });
    expect(within(tab).getByText('1')).toBeInTheDocument();
    expect(window.localStorage.getItem(`scarcity.chatSeen.${ALICE.id}.v1`)).toBe('5');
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
    openOoc();
    expect(await screen.findByText(/Chat could not be loaded/)).toBeInTheDocument();
    up = true;
    fireEvent.click(screen.getByRole('button', { name: 'Try again' }));
    await waitFor(() => expect(lines()).toHaveLength(2));
  });
});

describe('the chat field', () => {
  it('keeps its keys from the game, and Escape leaves it without closing the window', async () => {
    const { world } = await openChat();
    openOoc();
    const field = screen.getByRole('textbox', { name: 'Chat message' });
    field.focus();
    // Arrows step; 6 is the Log button's key; Tab and letters are commands' keys.
    for (const key of ['ArrowUp', 'ArrowLeft', '6', '1', 's', 'Tab', ' ']) {
      fireEvent.keyDown(field, { key });
    }
    fireEvent.keyDown(field, { key: 'Escape' });
    expect(field).not.toHaveFocus();
    expect(screen.getByRole('tab', { name: 'OOC' })).toBeInTheDocument();
    await act(() => new Promise((resolve) => setTimeout(resolve, 80)));
    expect(world.steps).toHaveLength(0);
    expect(world.otherActions).toHaveLength(0);
  });

  it('sends on Enter, but not on the Enter that ends an IME composition', async () => {
    const { calls } = await openChat();
    openOoc();
    const field = screen.getByRole('textbox', { name: 'Chat message' });
    fireEvent.change(field, { target: { value: 'にほん' } });
    fireEvent.keyDown(field, { key: 'Enter', isComposing: true });
    fireEvent.keyDown(field, { key: 'Enter', keyCode: 229 });
    expect(calls).not.toContain('POST /api/chat/messages');
    fireEvent.keyDown(field, { key: 'Enter' });
    expect(calls).toContain('POST /api/chat/messages');
  });

  it('says why a text is too long', async () => {
    await openChat();
    openOoc();
    const field = screen.getByRole('textbox', { name: 'Chat message' });
    fireEvent.change(field, { target: { value: '🐀'.repeat(501) } });
    expect(screen.getByText('Too long: 501 of 500 characters.')).toBeInTheDocument();
  });
});
