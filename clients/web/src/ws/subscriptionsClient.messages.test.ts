import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { clearClientMessages, getClientMessages } from '../log/clientMessages.ts';
import { StubWebSocket } from '../test/stubWebSocket.ts';
import { SubscriptionsClient } from './subscriptionsClient.ts';

function make() {
  return new SubscriptionsClient({
    url: 'wss://example.test/api/subscriptions/ws',
    getToken: () => 'jwt-1',
    WebSocketImpl: StubWebSocket,
    random: () => 0.999_999,
  });
}

function goLive(ws: StubWebSocket) {
  ws.open();
  ws.receive({ type: 'ready', user: 'u', username: 'alice' });
}

function startLive() {
  const client = make();
  client.start();
  const ws = StubWebSocket.last;
  goLive(ws);
  return { client, ws };
}

function kinds() {
  return getClientMessages().map((message) => `${message.type}/${message.level}`);
}

beforeEach(() => {
  vi.useFakeTimers();
  vi.spyOn(console, 'debug').mockImplementation(() => {});
  StubWebSocket.reset();
});
afterEach(() => {
  vi.useRealTimers();
});

describe('Client messages from the subscriptions socket', () => {
  it('says nothing of the first connect', () => {
    startLive();
    expect(getClientMessages()).toEqual([]);
  });

  it('reports a drop once, however many retries fail, and the recovery once', async () => {
    const { ws } = startLive();
    ws.serverClose(1012);
    expect(kinds()).toEqual(['ws-error/9']);
    expect(getClientMessages()[0]?.text).toContain('code 1012');
    await vi.advanceTimersByTimeAsync(2000);
    StubWebSocket.last.serverClose(1006);
    await vi.advanceTimersByTimeAsync(40_000);
    expect(kinds()).toEqual(['ws-error/9']);
    goLive(StubWebSocket.last);
    expect(kinds()).toEqual(['ws-error/9', 'connection/5']);
    StubWebSocket.last.serverClose(1006);
    expect(kinds()).toEqual(['ws-error/9', 'connection/5', 'ws-error/9']);
  });

  it('reports a recovery after a first connect that failed', async () => {
    make().start();
    StubWebSocket.last.onerror?.({});
    expect(kinds()).toEqual(['ws-error/9']);
    await vi.advanceTimersByTimeAsync(2000);
    goLive(StubWebSocket.last);
    expect(kinds()).toEqual(['ws-error/9', 'connection/5']);
  });

  it('reports a rejected token without the token', () => {
    const { ws } = startLive();
    ws.serverClose(4401);
    expect(getClientMessages()[0]?.text).toContain('rejected');
    expect(JSON.stringify(getClientMessages())).not.toContain('jwt-1');
  });

  it('reports nothing for a deliberate stop', () => {
    const { client } = startLive();
    client.stop();
    expect(getClientMessages()).toEqual([]);
    clearClientMessages();
  });
});
