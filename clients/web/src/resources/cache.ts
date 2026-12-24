import { useSyncExternalStore } from 'react';

/**
 * A resource exactly as the world API returns it: flat JSON (docs/resources.md).
 * `resourceKind` is `game`, `area` or `entity`; the rest is that kind's own keys.
 */
export interface Resource {
  id: string;
  resourceKind: string;
  version: number;
  children: string[];
  [key: string]: unknown;
}

/** Seen but out of sight now (fog of war): the server sends it as the user's character last saw it. */
export function isRemembered(resource: Resource): boolean {
  return resource.remembered === true;
}

/** A resource whose `children` may be missing: a change that did not touch them. */
export interface ResourceBody {
  id: string;
  resourceKind: string;
  version: number;
  children?: string[];
  [key: string]: unknown;
}

/**
 * A resource as a paged listing returns it (docs/resources.md, "Generic resource
 * API"): a game or an area has `childCounts` (how many children of each
 * `resourceKind`) in place of `children`; the others have `children`.
 */
export interface ListedResource extends ResourceBody {
  childCounts?: Record<string, number>;
}

/** In-memory resources keyed by id. Snapshots are immutable and replaced on every change. */
export class ResourceStore {
  private items: ReadonlyMap<string, Resource> = new Map();
  private staleIds: ReadonlySet<string> = new Set();
  private readonly listeners = new Set<() => void>();
  private batchDepth = 0;
  private dirty = false;

  get = (id: string): Resource | undefined => this.items.get(id);

  /** For useSyncExternalStore: a new Map instance after each change. */
  getSnapshot = (): ReadonlyMap<string, Resource> => this.items;

  isStale(id: string): boolean {
    return this.staleIds.has(id);
  }

  subscribe = (listener: () => void): (() => void) => {
    this.listeners.add(listener);
    return () => this.listeners.delete(listener);
  };

  /** Stores a fetched resource unless we already hold a newer version. */
  put(resource: Resource): boolean {
    const cached = this.items.get(resource.id);
    if (cached && cached.version > resource.version) return false;
    this.set(resource);
    return true;
  }

  /**
   * Applies a change carrying the whole resource: it replaces the cached one.
   * Its `children`, when it has none, stay as cached.
   */
  applyChange(change: ResourceBody): boolean {
    const cached = this.items.get(change.id);
    if (!cached) return false;
    const children: string[] = change.children ?? cached.children;
    this.set({ ...change, children });
    return true;
  }

  /** Marks a resource as out of date (it missed an update) until the next put. */
  markStale(id: string): void {
    if (this.staleIds.has(id) || !this.items.has(id)) return;
    this.staleIds = new Set(this.staleIds).add(id);
    this.items = new Map(this.items); // new snapshot so subscribers re-render
    this.emit();
  }

  clearStale(id: string): void {
    if (!this.staleIds.has(id)) return;
    const next = new Set(this.staleIds);
    next.delete(id);
    this.staleIds = next;
    this.items = new Map(this.items);
    this.emit();
  }

  /** Removes a resource from the store. */
  remove(id: string): boolean {
    if (!this.items.has(id)) return false;
    const next = new Map(this.items);
    next.delete(id);
    this.items = next;
    const stale = new Set(this.staleIds);
    stale.delete(id);
    this.staleIds = stale;
    this.emit();
    return true;
  }

  /** Returns all resource IDs in the store. */
  ids(): string[] {
    return [...this.items.keys()];
  }

  /** Execute a function within a batch context, deferring notifications until the end. */
  batch(batchFn: () => void): void {
    this.batchDepth++;
    try {
      batchFn();
    } finally {
      this.batchDepth--;
      if (this.batchDepth === 0 && this.dirty) {
        this.dirty = false;
        this.emit();
      }
    }
  }

  clear(): void {
    this.items = new Map();
    this.staleIds = new Set();
    this.emit();
  }

  private set(resource: Resource): void {
    const next = new Map(this.items);
    next.set(resource.id, resource);
    this.items = next;
    if (this.staleIds.has(resource.id)) {
      const stale = new Set(this.staleIds);
      stale.delete(resource.id);
      this.staleIds = stale;
    }
    this.emit();
  }

  private emit(): void {
    if (this.batchDepth > 0) {
      this.dirty = true;
      return;
    }
    for (const listener of [...this.listeners]) listener();
  }
}

/** All cached resources, re-rendering on change. */
export function useResources(store: ResourceStore): ReadonlyMap<string, Resource> {
  return useSyncExternalStore(store.subscribe, store.getSnapshot);
}
