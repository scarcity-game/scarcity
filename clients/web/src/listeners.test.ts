import { describe, expect, it } from 'vitest';
import { Listeners } from './listeners.ts';

describe('Listeners', () => {
  it('tells them in the order they subscribed, with what there is to tell', () => {
    const listeners = new Listeners<[number]>();
    const told: string[] = [];
    listeners.subscribe((seq) => told.push(`first ${seq}`));
    listeners.subscribe((seq) => told.push(`second ${seq}`));
    listeners.notify(7);
    expect(told).toEqual(['first 7', 'second 7']);
  });

  it('still tells one that leaves meanwhile, and one that joins only the next time', () => {
    const listeners = new Listeners();
    const told: string[] = [];
    function joins() {
      told.push('joined');
    }
    const leaves: (() => void)[] = [];
    function first() {
      told.push('first');
      for (const leave of leaves) leave();
      listeners.subscribe(joins);
    }
    leaves.push(listeners.subscribe(first));
    leaves.push(listeners.subscribe(() => told.push('leaving')));

    listeners.notify();
    expect(told).toEqual(['first', 'leaving']);

    told.length = 0;
    listeners.notify();
    expect(told).toEqual(['joined']);
  });
});
