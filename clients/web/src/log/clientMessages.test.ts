import { describe, expect, it } from 'vitest';
import { apiRequest } from '../api/client.ts';
import { json, mockApi, problem } from '../test/mockApi.ts';
import {
  CLIENT_MESSAGE_CAP,
  REPEAT_WINDOW_MS,
  getClientMessages,
  reportClientMessage,
  reportRestError,
} from './clientMessages.ts';

describe('the client message store', () => {
  it('keeps only the newest CLIENT_MESSAGE_CAP messages', () => {
    for (let i = 0; i < CLIENT_MESSAGE_CAP + 5; i++) reportClientMessage('connection', 5, `m${i}`);
    const kept = getClientMessages();
    expect(kept).toHaveLength(CLIENT_MESSAGE_CAP);
    expect(kept[0]?.text).toBe('m5');
    expect(kept.at(-1)?.text).toBe(`m${CLIENT_MESSAGE_CAP + 4}`);
  });

  it('drops the same failed request repeated within the window, not after it', () => {
    const t0 = new Date('2026-11-28T10:00:00Z');
    reportRestError('GET /x: down', t0);
    reportRestError('GET /x: down', new Date(t0.getTime() + 1000));
    reportRestError('GET /y: down', new Date(t0.getTime() + 2000));
    reportRestError('GET /x: down', new Date(t0.getTime() + REPEAT_WINDOW_MS + 1));
    expect(getClientMessages().map((message) => message.text)).toEqual([
      'GET /x: down',
      'GET /y: down',
      'GET /x: down',
    ]);
  });
});

describe('REST failures', () => {
  it('records a problem+json title and detail at level 8', async () => {
    mockApi({
      'GET /api/world/resources/a?x=1': () =>
        problem(503, { title: 'Service Unavailable', detail: 'world is draining' }),
    });
    await expect(apiRequest('/api/world/resources/a?x=1', { token: 'SECRET' })).rejects.toThrow();
    const [message] = getClientMessages();
    expect(message).toMatchObject({ category: 'client', type: 'rest-error', level: 8 });
    expect(message?.text).toBe(
      'GET /api/world/resources/a: HTTP 503 Service Unavailable: world is draining',
    );
    expect(new Date(message!.wallTime).toISOString()).toBe(message!.wallTime);
  });

  it('records that the server could not be reached, with no token or query', async () => {
    mockApi({});
    await expect(
      apiRequest('/api/world/resources?token=abc', { token: 'SECRET-JWT' }),
    ).rejects.toThrow();
    const text = getClientMessages()[0]?.text ?? '';
    expect(text).toBe('GET /api/world/resources: the server could not be reached');
    expect(JSON.stringify(getClientMessages())).not.toMatch(/SECRET|Bearer|abc/);
  });

  it('records a success body that is not JSON, and nothing for a success or a 304', async () => {
    mockApi({
      'GET /ok': () => json(200, { a: 1 }),
      'GET /nm': () => new Response(null, { status: 304 }),
      'GET /bad': () => new Response('<html>', { status: 200 }),
    });
    await apiRequest('/ok');
    await apiRequest('/nm', { ifNoneMatch: '"1"' });
    expect(getClientMessages()).toHaveLength(0);
    await expect(apiRequest('/bad')).rejects.toThrow();
    expect(getClientMessages()[0]?.text).toBe('GET /bad: the response was not valid JSON');
  });
});
