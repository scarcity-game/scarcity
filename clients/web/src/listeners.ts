/**
 * Who wants to be told of something, told in the order they subscribed. Who subscribes or leaves
 * while the others are being told changes nothing until the next time.
 */
export class Listeners<Told extends unknown[] = []> {
  private readonly listeners = new Set<(...told: Told) => void>();

  get size(): number {
    return this.listeners.size;
  }

  /** Returns what unsubscribes it. Bound, for `useSyncExternalStore`. */
  readonly subscribe = (listener: (...told: Told) => void): (() => void) => {
    this.listeners.add(listener);
    return () => {
      this.listeners.delete(listener);
    };
  };

  notify(...told: Told): void {
    for (const listener of [...this.listeners]) listener(...told);
  }

  clear(): void {
    this.listeners.clear();
  }
}
