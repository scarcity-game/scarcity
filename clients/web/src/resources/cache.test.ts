import { describe, expect, it, vi } from 'vitest';
import { ResourceStore, type Resource } from './cache.ts';

function createResource(
  id: string,
  version: number,
  state: Record<string, unknown> = {},
  children: string[] = [],
): Resource {
  return {
    id,
    resourceKind: id.split(':')[0] ?? '',
    version,
    children,
    ...state,
  };
}

describe('ResourceStore', () => {
  describe('applyPatch', () => {
    it('with children replaces the list', () => {
      const store = new ResourceStore();
      const initialResource = createResource('item:123', 1, {}, ['child1', 'child2']);
      store.put(initialResource);

      const patched = store.applyChange({
        id: 'item:123',
        resourceKind: 'item',
        version: 2,
        foo: 'bar',
        children: ['newChild1', 'newChild2'],
      });

      expect(patched).toBe(true);
      const updated = store.get('item:123')!;
      expect(updated.children).toEqual(['newChild1', 'newChild2']);
    });

    it('without children keeps it', () => {
      const store = new ResourceStore();
      const initialResource = createResource('item:123', 1, {}, ['child1', 'child2']);
      store.put(initialResource);

      const patched = store.applyChange({
        id: 'item:123',
        resourceKind: 'item',
        version: 2,
        foo: 'bar',
      });

      expect(patched).toBe(true);
      const updated = store.get('item:123')!;
      expect(updated.children).toEqual(['child1', 'child2']);
    });
  });

  describe('remove', () => {
    it('drops the resource and returns true and notifies once', () => {
      const store = new ResourceStore();
      const resource = createResource('item:123', 1, { foo: 'bar' });
      store.put(resource);

      const listener = vi.fn();
      store.subscribe(listener);

      const removed = store.remove('item:123');

      expect(removed).toBe(true);
      expect(store.get('item:123')).toBeUndefined();
      expect(listener).toHaveBeenCalledTimes(1);
    });

    it('of unknown id returns false and does not notify', () => {
      const store = new ResourceStore();
      const listener = vi.fn();
      store.subscribe(listener);

      const removed = store.remove('item:123');

      expect(removed).toBe(false);
      expect(listener).toHaveBeenCalledTimes(0);
    });
  });

  describe('batch', () => {
    it('with two puts notifies subscribers exactly once', () => {
      const store = new ResourceStore();
      const listener = vi.fn();
      store.subscribe(listener);

      function putTwo() {
        store.put(createResource('item:123', 1, { foo: 'bar' }));
        store.put(createResource('item:456', 1, { baz: 'qux' }));
      }
      store.batch(putTwo);

      expect(listener).toHaveBeenCalledTimes(1);
    });
  });

  describe('ids', () => {
    it('lists the ids', () => {
      const store = new ResourceStore();
      store.put(createResource('item:123', 1, {}));
      store.put(createResource('item:456', 1, {}));

      expect(store.ids()).toEqual(['item:123', 'item:456']);
    });
  });
});
