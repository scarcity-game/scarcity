import type { WebSocketLike } from '../ws/subscriptionsClient.ts';

/** A hand-written WebSocket stand-in that records what the client sends. */
export class StubWebSocket implements WebSocketLike {
  static instances: StubWebSocket[] = [];
  static reset(): void {
    StubWebSocket.instances = [];
  }
  static get last(): StubWebSocket {
    return StubWebSocket.instances[StubWebSocket.instances.length - 1]!;
  }

  onopen: ((event: unknown) => void) | null = null;
  onmessage: WebSocketLike['onmessage'] = null;
  onclose: ((event: { code: number; reason?: string }) => void) | null = null;
  onerror: ((event: unknown) => void) | null = null;
  sent: Record<string, unknown>[] = [];
  closed = false;

  constructor(readonly url: string) {
    StubWebSocket.instances.push(this);
  }

  send(payload: string): void {
    this.sent.push(JSON.parse(payload) as Record<string, unknown>);
  }

  close(code = 1005): void {
    this.closed = true;
    this.onclose?.({ code });
  }

  // Server side helpers.
  open(): void {
    this.onopen?.({});
  }
  receive(frame: Record<string, unknown>): void {
    this.receiveText(JSON.stringify(frame));
  }
  receiveText(text: string): void {
    const event = new MessageEvent<unknown>('message');
    event.initMessageEvent('message', false, false, text);
    this.onmessage?.(event);
  }
  serverClose(code: number): void {
    this.closed = true;
    this.onclose?.({ code });
  }
  types(): unknown[] {
    return this.sent.map((frame) => frame.type);
  }
}
