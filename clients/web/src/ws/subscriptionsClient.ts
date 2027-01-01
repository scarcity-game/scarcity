import { chatMessageOf, type ChatMessage } from '../chat/chatApi.ts';
import { reportConnection, reportSocketError } from '../log/clientMessages.ts';
import { numberField } from '../resources/fields.ts';
import type { Change, ChangeBatch } from '../resources/sync.ts';

// Client for the subscriptions WebSocket (protocol: docs/websocket.md).
// Framework free; the WebSocket constructor and timers can be injected for
// tests.

export type ConnectionStatus = 'connecting' | 'live' | 'reconnecting' | 'closed';

/** A frame (docs/websocket.md); a `changes` one holds a batch. */
export interface ServerMessage extends Partial<ChangeBatch> {
  type: string;
  area?: string;
  checksum?: string;
  /** Text in an `error` frame, a chat message in a `chat` one. */
  message?: unknown;
  /** Of a `chat-deleted` frame. */
  id?: unknown;
}

export interface SubscriptionsHandlers {
  onStatus?(status: ConnectionStatus, lastError: string | null): void;
  /** On subscribe and about every 30 s: the server's version checksum of the area. */
  onChecksum?(area: string, checksum: string, logSeq?: number): void;
  onChanges?(area: string, batch: ChangeBatch): void;
  /** Load the area afresh (an entity arrived by stairs, or its batch was too big). */
  onReload?(area: string, logSeq?: number): void;
  /** On every `ready`, the first and each after a reconnect. */
  onReady?(): void;
  /** Of the chat room (docs/chat.md), with or without a subscription. */
  onChat?(message: ChatMessage): void;
  onChatDeleted?(id: number): void;
  onSubscribed?(area: string): void;
  onUnsubscribed?(area: string): void;
  onError?(message: string): void;
  onPong?(): void;
  /** The token is missing, or was refused (4401) and the session can't be renewed. No reconnect follows. */
  onUnauthorized?(): void;
}

export interface WebSocketLike {
  onopen: ((event: unknown) => void) | null;
  onmessage: ((event: Pick<MessageEvent<unknown>, 'data'>) => void) | null;
  onclose: ((event: { code: number; reason?: string }) => void) | null;
  onerror: ((event: unknown) => void) | null;
  send(payload: string): void;
  close(code?: number, reason?: string): void;
}

export interface Timers {
  setTimeout(task: () => void, ms: number): unknown;
  clearTimeout(handle: unknown): void;
  setInterval(task: () => void, ms: number): unknown;
  clearInterval(handle: unknown): void;
}

export interface SubscriptionsClientOptions {
  url: string;
  getToken: () => string | null;
  /** Gets a session past a token that was refused; whether there is one. Without it a refusal is final. */
  renew?: (token: string) => Promise<boolean>;
  handlers?: SubscriptionsHandlers;
  WebSocketImpl?: new (url: string) => WebSocketLike;
  timers?: Timers;
  /** A number in [0, 1) that jitters each reconnect wait into its upper half. Default `Math.random`. */
  random?: () => number;
}

export const PING_INTERVAL_MS = 25_000;
export const BACKOFF_START_MS = 1_000;
export const BACKOFF_MAX_MS = 30_000;
export const CLOSE_UNAUTHORIZED = 4401;

// Looked up at call time so fake timers installed later are honoured.
const globalTimers: Timers = {
  setTimeout: (task, ms) => globalThis.setTimeout(task, ms),
  clearTimeout: (handle) => globalThis.clearTimeout(handle as number),
  setInterval: (task, ms) => globalThis.setInterval(task, ms),
  clearInterval: (handle) => globalThis.clearInterval(handle as number),
};

export function defaultSocketUrl(loc: Pick<Location, 'protocol' | 'host'> = window.location) {
  return `${loc.protocol === 'https:' ? 'wss' : 'ws'}://${loc.host}/api/subscriptions/ws`;
}

/**
 * The socket for one area: the area is the hash key that routes it to the area's subscriptions pod
 * (docs/websocket.md, "Endpoint"). Sent unencoded: an id is query-safe, and the router hashes the
 * value as sent, so every client must send it alike.
 */
export function areaSocketUrl(
  area: string,
  loc: Pick<Location, 'protocol' | 'host'> = window.location,
) {
  return `${defaultSocketUrl(loc)}?area=${area}`;
}

export class SubscriptionsClient {
  status: ConnectionStatus = 'closed';
  lastError: string | null = null;

  private socket: WebSocketLike | null = null;
  private ready = false;
  private stopped = true;
  private backoff = BACKOFF_START_MS;
  private reconnectTimer: unknown = null;
  private pingTimer: unknown = null;
  private attempts = 0;
  /** A failure was reported and no recovery since: the next `ready` is a recovery. */
  private failureReported = false;
  private readonly wanted = new Set<string>();
  private readonly timers: Timers;

  constructor(private readonly options: SubscriptionsClientOptions) {
    this.timers = options.timers ?? globalTimers;
  }

  start(): void {
    if (!this.stopped) return;
    this.stopped = false;
    this.attempts = 0;
    this.backoff = BACKOFF_START_MS;
    this.connect();
  }

  /** Closes the socket for good (e.g. on logout or when leaving the page). */
  stop(): void {
    this.stopped = true;
    this.clearTimers();
    const socket = this.socket;
    this.socket = null;
    this.ready = false;
    if (socket) {
      detach(socket);
      try {
        socket.close(1000);
      } catch {
        // already closed
      }
    }
    this.setStatus('closed');
  }

  /** Remembered across reconnects; sent once the server said `ready`. */
  subscribe(area: string): void {
    this.wanted.add(area);
    if (this.ready) this.send({ type: 'subscribe', area });
  }

  unsubscribe(area: string): void {
    this.wanted.delete(area);
    if (this.ready) this.send({ type: 'unsubscribe', area });
  }

  private connect(): void {
    const token = this.options.getToken();
    this.setStatus(this.attempts === 0 ? 'connecting' : 'reconnecting');
    this.attempts++;
    const socket = this.openSocket();
    if (socket === null) return;
    this.socket = socket;
    const lost = this.lostHandler(socket, token);
    socket.onopen = () => this.onOpen(socket, token);
    socket.onmessage = (event) => this.onMessage(event.data);
    socket.onerror = () => {
      this.lastError = 'WebSocket error';
      console.debug('[ws] error');
      closeQuietly(socket);
      lost(null);
    };
    socket.onclose = (event) => lost(event.code);
  }

  // A new socket, or null (and a reconnect scheduled) if it could not be made.
  private openSocket(): WebSocketLike | null {
    const Impl =
      this.options.WebSocketImpl ??
      (globalThis.WebSocket as unknown as new (url: string) => WebSocketLike);
    try {
      return new Impl(this.options.url);
    } catch (err) {
      this.lastError = err instanceof Error ? err.message : String(err);
      if (!this.stopped) this.reportFailure(null);
      this.scheduleReconnect();
      return null;
    }
  }

  // What to do once when `socket` is gone: reconnect, with a newer token if the server refused `token`.
  private lostHandler(socket: WebSocketLike, token: string | null): (code: number | null) => void {
    let dead = false;
    return (code) => {
      if (dead || this.socket !== socket) return;
      dead = true;
      this.socket = null;
      this.ready = false;
      this.clearTimers();
      detach(socket);
      console.debug('[ws] closed', code);
      if (code === CLOSE_UNAUTHORIZED) {
        void this.refused(token);
        return;
      }
      if (this.stopped) return;
      this.reportFailure(code);
      this.scheduleReconnect();
    };
  }

  // The first failure after a recovery (or the start) is reported; the retries after it are not.
  private reportFailure(code: number | null): void {
    if (this.failureReported) return;
    this.failureReported = true;
    reportSocketError(`The subscriptions socket ${failureText(code)}`);
  }

  // The server closes every socket when its token runs out, so this is no failure while the session goes on. A new token
  // waits its turn like any reconnect, in case it is refused too.
  private async refused(token: string | null): Promise<void> {
    if (token !== null && this.options.renew) {
      this.setStatus('reconnecting');
      await this.options.renew(token);
      if (this.stopped) return;
      if (this.options.getToken() !== null) {
        this.scheduleReconnect();
        return;
      }
    }
    if (!this.stopped) this.reportFailure(CLOSE_UNAUTHORIZED);
    this.giveUp();
  }

  private giveUp(): void {
    this.stopped = true;
    this.setStatus('closed');
    this.options.handlers?.onUnauthorized?.();
  }

  private onOpen(socket: WebSocketLike, token: string | null): void {
    if (token === null) {
      // No session: nothing to authenticate with.
      this.lastError = 'No session token';
      detach(socket);
      this.socket = null;
      closeQuietly(socket, 1000);
      this.giveUp();
      return;
    }
    console.debug('[ws] open, sending auth');
    this.send({ type: 'auth', token });
  }

  private onMessage(payload: unknown): void {
    const frame = parseFrame(payload);
    if (frame === null) return;
    console.debug('[ws] <-', frame.type, frame.area ?? '');
    // unknown frame types are ignored
    if (Object.hasOwn(this.frameHandlers, frame.type)) this.frameHandlers[frame.type]!(frame);
  }

  private readonly frameHandlers: Record<string, (frame: ServerMessage) => void> = {
    ready: () => this.onReady(),
    chat: (frame) => {
      const message = chatMessageOf(frame.message);
      if (message) this.options.handlers?.onChat?.(message);
    },
    'chat-deleted': (frame) => {
      if (typeof frame.id === 'number') this.options.handlers?.onChatDeleted?.(frame.id);
    },
    subscribed: (frame) => {
      if (frame.area) this.options.handlers?.onSubscribed?.(frame.area);
    },
    unsubscribed: (frame) => {
      if (frame.area) this.options.handlers?.onUnsubscribed?.(frame.area);
    },
    checksum: (frame) => {
      if (frame.area && typeof frame.checksum === 'string') {
        this.options.handlers?.onChecksum?.(
          frame.area,
          frame.checksum,
          numberField(frame, 'logSeq'),
        );
      }
    },
    changes: (frame) => {
      if (frame.area && Array.isArray(frame.changes)) {
        this.options.handlers?.onChanges?.(frame.area, batchOf(frame, frame.changes));
      }
    },
    reload: (frame) => {
      if (frame.area) this.options.handlers?.onReload?.(frame.area, numberField(frame, 'logSeq'));
    },
    pong: () => this.options.handlers?.onPong?.(),
    error: (frame) => {
      this.lastError = typeof frame.message === 'string' ? frame.message : 'Server error';
      this.options.handlers?.onError?.(this.lastError);
      this.setStatus(this.status);
    },
  };

  private onReady(): void {
    if (this.failureReported) reportConnection('The subscriptions socket is live again');
    this.failureReported = false;
    this.ready = true;
    this.backoff = BACKOFF_START_MS;
    this.attempts = 1;
    this.lastError = null;
    this.setStatus('live');
    if (this.pingTimer !== null) this.timers.clearInterval(this.pingTimer);
    this.pingTimer = this.timers.setInterval(() => this.send({ type: 'ping' }), PING_INTERVAL_MS);
    for (const area of this.wanted) this.send({ type: 'subscribe', area });
    this.options.handlers?.onReady?.();
  }

  private send(frame: Record<string, unknown>): void {
    try {
      this.socket?.send(JSON.stringify(frame));
      console.debug('[ws] ->', frame.type, frame.area ?? '');
    } catch {
      // The close event will follow and trigger the reconnect.
    }
  }

  private scheduleReconnect(): void {
    this.setStatus('reconnecting');
    // Jittered into the wait's upper half, so sockets cut off together (a drain's 1012, a router
    // restart) don't all reconnect together (docs/websocket.md, "Reconnecting").
    const random = this.options.random ?? Math.random;
    const delay = Math.round(this.backoff / 2 + random() * (this.backoff / 2));
    this.backoff = Math.min(this.backoff * 2, BACKOFF_MAX_MS);
    console.debug('[ws] reconnecting in', delay, 'ms');
    this.reconnectTimer = this.timers.setTimeout(() => {
      this.reconnectTimer = null;
      if (!this.stopped) this.connect();
    }, delay);
  }

  private clearTimers(): void {
    if (this.pingTimer !== null) this.timers.clearInterval(this.pingTimer);
    if (this.reconnectTimer !== null) this.timers.clearTimeout(this.reconnectTimer);
    this.pingTimer = null;
    this.reconnectTimer = null;
  }

  private setStatus(status: ConnectionStatus): void {
    this.status = status;
    this.options.handlers?.onStatus?.(status, this.lastError);
  }
}

function failureText(code: number | null): string {
  if (code === null) return 'failed; reconnecting';
  if (code === CLOSE_UNAUTHORIZED) return 'was rejected: the session is invalid or expired';
  return `closed (code ${code}); reconnecting`;
}

function detach(socket: WebSocketLike): void {
  socket.onopen = null;
  socket.onmessage = null;
  socket.onclose = null;
  socket.onerror = null;
}

function batchOf(frame: ServerMessage, changes: Change[]): ChangeBatch {
  return {
    changes,
    fromLogSeq: numberField(frame, 'fromLogSeq'),
    logSeq: numberField(frame, 'logSeq'),
    part: numberField(frame, 'part'),
    parts: numberField(frame, 'parts'),
  };
}

// The frame, or null if it is not a JSON object with a string `type`.
function parseFrame(payload: unknown): ServerMessage | null {
  if (typeof payload !== 'string') return null;
  let frame: ServerMessage;
  try {
    frame = JSON.parse(payload) as ServerMessage;
  } catch {
    return null;
  }
  return typeof frame === 'object' && frame !== null && typeof frame.type === 'string'
    ? frame
    : null;
}

function closeQuietly(socket: WebSocketLike, code?: number): void {
  try {
    if (code === undefined) socket.close();
    else socket.close(code);
  } catch {
    // already closed
  }
}
