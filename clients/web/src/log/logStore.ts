import { useSyncExternalStore } from 'react';
import type { LogEntry, LogPage } from './types.ts';

export type FetchPage = (after: number, limit: number, signal?: AbortSignal) => Promise<LogPage>;

export const MAX_ENTRIES = 2000;

export interface LogStoreOptions {
  pollMs?: number;
  pageSize?: number;
  max?: number;
}

/**
 * The newest entries of one area's log (at most `max`), kept in a store a
 * replay can reuse. It pages from `after` 0 until it reaches `last`, then
 * polls for what is new. The log may hold entries this reader is not shown
 * (fog of war): a read that runs out before `last` has read up to it.
 */
export class LogStore {
  private entries: readonly LogEntry[] = [];
  private error: string | null = null;
  private lastSeq = 0;
  private positioned = false;
  private running = false;
  private live = false;
  private seenLogSeq = false;
  private reading = false;
  private again = false;
  private requested = 0;
  private gen = 0;
  private timer: ReturnType<typeof setTimeout> | null = null;
  private controller: AbortController | null = null;
  private readonly listeners = new Set<() => void>();
  private readonly readListeners = new Set<(seq: number) => void>();
  private readonly pollMs: number;
  private readonly pageSize: number;
  private readonly max: number;

  constructor(
    private readonly fetchPage: FetchPage,
    options: LogStoreOptions = {},
  ) {
    this.pollMs = options.pollMs ?? 1000;
    this.pageSize = options.pageSize ?? 500;
    this.max = options.max ?? MAX_ENTRIES;
  }

  getSnapshot = (): readonly LogEntry[] => this.entries;

  getError = (): string | null => this.error;

  subscribe = (listener: () => void): (() => void) => {
    this.listeners.add(listener);
    return () => {
      this.listeners.delete(listener);
    };
  };

  /** Told the seq the log has been read through, after each read and for a seq already read. */
  onRead(listener: (seq: number) => void): () => void {
    this.readListeners.add(listener);
    return () => {
      this.readListeners.delete(listener);
    };
  }

  start(): void {
    if (this.running) return;
    this.running = true;
    void this.readNow();
  }

  stop(): void {
    this.running = false;
    this.gen += 1;
    this.reading = false;
    this.again = false;
    this.requested = 0;
    this.clearTimer();
    this.controller?.abort();
    this.controller = null;
  }

  clear(): void {
    this.entries = [];
    this.lastSeq = 0;
    this.positioned = false;
    this.requested = 0;
    this.error = null;
    this.emit();
  }

  /**
   * Tell the store whether the subscriptions socket is live. While it is not,
   * the store polls every pollMs. On becoming live it reads once, and keeps
   * polling until the first logSeq arrives (an older server never sends one).
   */
  setLive(live: boolean): void {
    if (live === this.live) return;
    this.live = live;
    this.seenLogSeq = false;
    if (!this.running) return;
    if (live) {
      void this.readNow();
    } else {
      this.schedule();
    }
  }

  /** The log now ends at seq `seq` (logSeq of a changes, checksum or reload message). */
  notifyLogSeq(seq: number): void {
    if (!this.running) return;
    this.seenLogSeq = true;
    if (this.live && !this.reading) this.clearTimer();
    if (seq <= this.lastSeq) {
      if (!this.reading) this.emitRead();
      return;
    }
    if (this.reading) {
      // A read is in flight; one more follows only if seq is beyond what it was asked for.
      if (seq > this.requested) {
        this.requested = seq;
        this.again = true;
      }
    } else {
      this.requested = seq;
      void this.readNow();
    }
  }

  private emit(): void {
    for (const listener of [...this.listeners]) listener();
  }

  private emitRead(): void {
    for (const listener of [...this.readListeners]) listener(this.lastSeq);
  }

  private clearTimer(): void {
    if (this.timer !== null) clearTimeout(this.timer);
    this.timer = null;
  }

  private schedule(): void {
    if (!this.running || this.reading || this.timer !== null) return;
    if (this.live && this.seenLogSeq) return;
    this.timer = setTimeout(() => {
      this.timer = null;
      void this.readNow();
    }, this.pollMs);
  }

  private async readNow(): Promise<void> {
    if (!this.running || this.reading) return;
    this.reading = true;
    this.clearTimer();
    const gen = this.gen;
    const controller = new AbortController();
    this.controller = controller;
    do {
      if (!(await this.syncRound(controller.signal, gen))) return;
    } while (this.again);
    this.reading = false;
    this.schedule();
    if (this.error === null) this.emitRead();
  }

  // One sync and what it did to the error. False when the store was reset meanwhile.
  private async syncRound(signal: AbortSignal, gen: number): Promise<boolean> {
    this.again = false;
    const error = await this.trySync(signal);
    if (gen !== this.gen) return false;
    if (error !== this.error) {
      this.error = error;
      this.emit();
    }
    if (error !== null) this.again = false;
    return true;
  }

  // Syncs once; the error's message, or null if it went well.
  private async trySync(signal: AbortSignal): Promise<string | null> {
    try {
      await this.syncOnce(signal);
      return null;
    } catch (err) {
      return err instanceof Error ? err.message : String(err);
    }
  }

  private async syncOnce(signal: AbortSignal): Promise<void> {
    if (!this.positioned && !(await this.position(signal))) return;
    while (await this.pullPage(signal)) {
      // more to read
    }
  }

  // First sync: ask for one entry to learn first and last, then start so
  // that at most `max` entries are loaded. False when there is nothing to read.
  private async position(signal: AbortSignal): Promise<boolean> {
    const probe = await this.fetchPage(0, 1, signal);
    if (!this.running) return false;
    if (probe.first === null || probe.last === null) return false;
    this.lastSeq = Math.max(probe.first - 1, probe.last - this.max);
    this.positioned = true;
    return true;
  }

  // Reads and keeps one page. True when there is more to read.
  private async pullPage(signal: AbortSignal): Promise<boolean> {
    const page = await this.fetchPage(this.lastSeq, this.pageSize, signal);
    if (!this.running) return false;
    if (page.first !== null && page.first > this.lastSeq + 1) {
      // Pruned: what we hold is no longer contiguous with the log. Start over.
      this.entries = [];
      this.lastSeq = page.first - 1;
      this.emit();
      return true;
    }
    const newest = page.entries[page.entries.length - 1];
    if (newest !== undefined) this.append(page.entries, newest.seq);
    const last = page.last ?? this.lastSeq;
    // A page that isn't full holds all there is to see: the rest up to `last` is hidden from us.
    if (page.entries.length < this.pageSize) this.lastSeq = Math.max(this.lastSeq, last);
    return this.lastSeq < last;
  }

  private append(added: readonly LogEntry[], newestSeq: number): void {
    const all = [...this.entries, ...added];
    this.entries = all.length > this.max ? all.slice(all.length - this.max) : all;
    this.lastSeq = newestSeq;
    this.emit();
  }
}

export function useLogEntries(store: LogStore): readonly LogEntry[] {
  return useSyncExternalStore(store.subscribe, store.getSnapshot);
}

export function useLogError(store: LogStore): string | null {
  return useSyncExternalStore(store.subscribe, store.getError);
}
