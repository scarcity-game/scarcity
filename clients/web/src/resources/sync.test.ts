import { describe, expect, it, vi } from 'vitest';
import { ResourceStore, type Resource } from './cache.ts';
import { applyUpdate, AreaSync, BULK_THRESHOLD, BY_ID_LIMIT, type Change } from './sync.ts';
import { checksumHex, versionChecksum } from './versionChecksum.ts';

function makeResource(
  id: string,
  version: number,
  state: Record<string, unknown> = {},
  children: string[] = [],
): Resource {
  return { id, resourceKind: id.split(':')[0] ?? '', version, children, ...state };
}

const AREA = 'area:00000000-0000-4000-8000-0000000000a1';
const E1 = 'entity:00000000-0000-4000-8000-0000000000e1';
const E2 = 'entity:00000000-0000-4000-8000-0000000000e2';
const E3 = 'entity:00000000-0000-4000-8000-0000000000e3';

function update(id: string, version: number, delta: Partial<Change> = {}): Change {
  return {
    resourceKind: id.split(':')[0],
    id,
    version,
    ...delta,
  };
}

/** A world: what GET, children and versions answer. `'same'` answers 304. */
function setup(server: Record<string, Resource | 'same'>, logSeq?: number) {
  const store = new ResourceStore();
  const gets: [string, number | undefined][] = [];
  const get = vi.fn(async (id: string, version?: number) => {
    gets.push([id, version]);
    const resource = server[id];
    if (!resource) throw new Error(`404 ${id}`);
    return resource === 'same' ? undefined : resource;
  });
  const children = vi.fn(async (id: string) => {
    const area = server[id];
    return area && area !== 'same'
      ? area.children
          .map((childId) => server[childId])
          .filter((child): child is Resource => !!child && child !== 'same')
      : [];
  });
  const versions = vi.fn(async (id: string) => {
    const out: Record<string, number> = {};
    for (const resource of Object.values(server))
      if (resource !== 'same') out[resource.id] = resource.version;
    return {
      id,
      versions: out,
      checksum: checksumHex(versionChecksum(Object.entries(out))),
      logSeq,
    };
  });
  const byId = vi.fn(async (ids: readonly string[]) =>
    ids.map((id) => server[id]).filter((found): found is Resource => !!found && found !== 'same'),
  );
  const onError = vi.fn();
  const sync = new AreaSync(AREA, store, { get, byId, children, versions }, onError);
  function settle() {
    return new Promise((resolve) => setTimeout(resolve, 0));
  }
  return { store, sync, gets, get, byId, children, versions, onError, settle };
}

function checksumOf(rs: Resource[]): string {
  return checksumHex(versionChecksum(rs.map((resource) => [resource.id, resource.version])));
}

describe('applyUpdate', () => {
  it('sets, unsets and moves children, keeping the rest', () => {
    const before = makeResource(E1, 4, { hp: 3, name: 'm', controller: { kind: 'service' } }, [
      'item:a',
      'item:b',
    ]);
    const after = applyUpdate(
      before,
      update(E1, 5, {
        set: { hp: 2 },
        unset: ['controller'],
        childrenAdded: ['item:c'],
        childrenRemoved: ['item:a'],
      }),
      5,
    );
    expect(after).toEqual(makeResource(E1, 5, { hp: 2, name: 'm' }, ['item:b', 'item:c']));
  });
});

describe('AreaSync: loading', () => {
  it('loads the area and every page of its children', async () => {
    const area = makeResource(AREA, 3, {}, [E1, E2]);
    const { store, sync } = setup({
      [AREA]: area,
      [E1]: makeResource(E1, 1),
      [E2]: makeResource(E2, 2),
    });
    await sync.load();
    expect(store.ids().sort()).toEqual([AREA, E1, E2].sort());
  });

  it('loads the items of the entities too, which a page of the area does not list', async () => {
    const I1 = 'item:00000000-0000-4000-8000-0000000000b1';
    const I2 = 'item:00000000-0000-4000-8000-0000000000b2';
    const { store, sync } = setup({
      [AREA]: makeResource(AREA, 3, {}, [E1, E2]),
      [E1]: makeResource(E1, 1, {}, [I1]),
      [E2]: makeResource(E2, 2, { prototype: 'stash' }, [I2]),
      [I1]: makeResource(I1, 1),
      [I2]: makeResource(I2, 1),
    });
    await sync.load();
    expect(store.ids().sort()).toEqual([AREA, E1, E2, I1, I2].sort());
  });
});

describe('AreaSync: changes', () => {
  async function loaded(extra: Record<string, Resource | 'same'> = {}) {
    const harness = setup({
      [AREA]: makeResource(AREA, 3, {}, [E1]),
      [E1]: makeResource(E1, 4, { x: 1 }),
      ...extra,
    });
    await harness.sync.load();
    harness.gets.length = 0;
    return harness;
  }

  it('applies an update at cached + 1 without a GET', async () => {
    const { store, sync, gets, settle } = await loaded();
    sync.handleChanges({ changes: [update(E1, 5, { set: { x: 2 } })] });
    await settle();
    expect(store.get(E1)).toEqual(makeResource(E1, 5, { x: 2 }));
    expect(gets).toEqual([]);
  });

  it('ignores a duplicate or older update', async () => {
    const { store, sync, gets, settle } = await loaded();
    sync.handleChanges({
      changes: [update(E1, 4, { set: { x: 9 } }), update(E1, 3, { set: { x: 9 } })],
    });
    await settle();
    expect(store.get(E1)?.x).toBe(1);
    expect(gets).toEqual([]);
  });

  it('GETs on a version gap, with the cached version', async () => {
    const { sync, gets, settle } = await loaded();
    sync.handleChanges({ changes: [update(E1, 7, { set: { x: 7 } })] });
    await settle();
    expect(gets).toEqual([[E1, 4]]);
  });

  it('reads a stub, and an update of a resource it does not hold, together', async () => {
    const { sync, byId, settle } = await loaded({ [E2]: makeResource(E2, 2) });
    sync.handleChanges({ changes: [update(E1, 5), update(E2, 2, { set: {} })] });
    await settle();
    expect(byId.mock.calls).toEqual([[[E1, E2]]]);
  });

  it('adds a created child to the area and GETs it', async () => {
    const { store, sync, gets, settle } = await loaded({ [E2]: makeResource(E2, 1, { x: 5 }) });
    sync.handleChanges({
      changes: [
        update(AREA, 4, { set: { time: 2 }, childrenAdded: [E2] }),
        { resourceKind: 'entity', id: E2, version: 1, created: true },
      ],
    });
    await settle();
    expect(store.get(AREA)?.children).toEqual([E1, E2]);
    expect(store.get(E2)).toEqual(makeResource(E2, 1, { x: 5 }));
    expect(gets).toEqual([[E2, undefined]]);
  });

  it('drops a deleted resource and what is under it', async () => {
    const { store, sync, settle } = await loaded();
    store.put(makeResource(E1, 4, { x: 1 }, ['item:i']));
    store.put(makeResource('item:i', 1));
    sync.handleChanges({
      changes: [
        update(AREA, 4, { childrenRemoved: [E1] }),
        { resourceKind: 'entity', id: E1, deleted: true },
      ],
    });
    await settle();
    expect(store.get(E1)).toBeUndefined();
    expect(store.get('item:i')).toBeUndefined();
    expect(store.get(AREA)?.children).toEqual([]);
  });

  it('notifies subscribers once per batch', async () => {
    const { store, sync, settle } = await loaded();
    const listener = vi.fn();
    store.subscribe(listener);
    sync.handleChanges({
      changes: [update(AREA, 4, { set: { time: 2 } }), update(E1, 5, { set: { x: 2 } })],
    });
    await settle();
    expect(listener).toHaveBeenCalledTimes(1);
  });
});

describe('AreaSync: the logSeq chain', () => {
  async function loadedAt(logSeq: number) {
    const harness = setup(
      { [AREA]: makeResource(AREA, 3, {}, [E1]), [E1]: makeResource(E1, 4) },
      logSeq,
    );
    await harness.sync.load();
    harness.sync.handleChecksum(harness.sync.checksum(), logSeq);
    return harness;
  }

  it('follows consecutive batches without a resync', async () => {
    const { sync, versions, settle } = await loadedAt(10);
    sync.handleChanges({ changes: [update(E1, 5, { set: {} })], fromLogSeq: 10, logSeq: 12 });
    sync.handleChanges({ changes: [update(E1, 6, { set: {} })], fromLogSeq: 12, logSeq: 13 });
    await settle();
    expect(sync.logSeq).toBe(13);
    expect(versions).not.toHaveBeenCalled();
  });

  it('resyncs when a batch starts past the head it holds', async () => {
    const { sync, versions, settle } = await loadedAt(10);
    sync.handleChanges({ changes: [update(E1, 6, { set: {} })], fromLogSeq: 11, logSeq: 12 });
    await settle();
    expect(versions).toHaveBeenCalledTimes(1);
  });

  it('moves on after the last part of a split batch, whose parts repeat fromLogSeq', async () => {
    const { sync, versions, settle } = await loadedAt(10);
    sync.handleChanges({
      changes: [update(E1, 5, { set: {} })],
      fromLogSeq: 10,
      logSeq: 14,
      part: 1,
      parts: 2,
    });
    expect(sync.logSeq).toBe(10);
    sync.handleChanges({
      changes: [update(AREA, 4, { set: {} })],
      fromLogSeq: 10,
      logSeq: 14,
      part: 2,
      parts: 2,
    });
    await settle();
    expect(sync.logSeq).toBe(14);
    expect(versions).not.toHaveBeenCalled();
  });
});

describe('AreaSync: checksum and resync', () => {
  it('a matching checksum changes nothing; one that came before the load is checked after it', async () => {
    const area = makeResource(AREA, 3, {}, [E1]);
    const e1 = makeResource(E1, 4);
    const { sync, versions, settle } = setup({ [AREA]: area, [E1]: e1 });
    sync.handleChecksum(checksumOf([area, e1]), 5);
    await sync.load();
    await settle();
    expect(versions).not.toHaveBeenCalled();
    expect(sync.logSeq).toBe(5);
  });

  it('a mismatch resyncs: reads what differs or is missing, drops what world does not list', async () => {
    const server: Record<string, Resource> = {
      [AREA]: makeResource(AREA, 5, {}, [E1, E2]),
      [E1]: makeResource(E1, 4),
      [E2]: makeResource(E2, 1),
    };
    const { store, sync, gets, byId, settle } = setup(server, 40);
    await sync.load();
    gets.length = 0;
    // Batches this client never saw: E2 went, E3 came, E1 moved on.
    server[AREA] = makeResource(AREA, 6, {}, [E1, E3]);
    server[E1] = makeResource(E1, 6, { x: 6 });
    server[E3] = makeResource(E3, 1);
    delete server[E2];

    sync.handleChecksum('ffffffff', 40);
    for (let i = 0; i < 4; i++) await settle();

    expect(store.get(E2)).toBeUndefined();
    expect(byId.mock.calls.flatMap(([ids]) => ids).sort()).toEqual([AREA, E1, E3].sort());
    expect(store.get(E1)?.version).toBe(6);
    expect(store.get(AREA)?.children).toEqual([E1, E3]);
    expect(sync.logSeq).toBe(40);
  });

  it('skips the comparison while a GET is in flight', async () => {
    const { sync, versions, settle } = setup({ [AREA]: makeResource(AREA, 3, {}, []) });
    await sync.load();
    void sync.refresh([AREA]);
    sync.handleChecksum('ffffffff');
    await settle();
    expect(versions).not.toHaveBeenCalled();
  });
});

function cellId(i: number): string {
  return `cell:00000000-0000-4000-8000-${String(i).padStart(12, '0')}`;
}
const MANY = BULK_THRESHOLD + 4;

/** A server with an area of `n` cells at version 1, loaded, then every cell moved on to version 2. */
async function cellsMoved(count: number, extra: Record<string, Resource> = {}) {
  const ids = Array.from({ length: count }, (_, i) => cellId(i));
  const server: Record<string, Resource> = { [AREA]: makeResource(AREA, 1, {}, ids), ...extra };
  for (const id of ids) server[id] = makeResource(id, 1);
  const harness = setup(server, 7);
  await harness.sync.load();
  harness.get.mockClear();
  harness.children.mockClear();
  harness.gets.length = 0;
  for (const id of ids) server[id] = makeResource(id, 2);
  return { ...harness, server, ids };
}

describe('AreaSync: bulk resync', () => {
  it('loads many differing cells by page, with no GET each', async () => {
    const { store, sync, children, gets, server } = await cellsMoved(MANY);
    await sync.resync();
    expect(children).toHaveBeenCalledTimes(1);
    expect(gets.filter(([id]) => id.startsWith('cell:'))).toEqual([]);
    for (const resource of Object.values(server))
      expect(store.get(resource.id)?.version).toBe(resource.version);
    expect(sync.logSeq).toBe(7);
  });

  it('reads by id, in one request, when few differ', async () => {
    const { sync, children, byId, ids } = await cellsMoved(BULK_THRESHOLD);
    await sync.resync();
    await new Promise((resolve) => setTimeout(resolve, 0));
    expect(children).not.toHaveBeenCalled();
    expect(byId.mock.calls.map(([asked]) => [...asked].sort())).toEqual([[...ids].sort()]);
  });

  it('the bulk load lists the items of entities too, so no GET is left for them', async () => {
    const ITEM = 'item:00000000-0000-4000-8000-0000000000f1';
    const { store, sync, children, gets, server } = await cellsMoved(MANY - 1, {
      [E1]: makeResource(E1, 1, {}, [ITEM]),
      [ITEM]: makeResource(ITEM, 1),
    });
    server[AREA] = makeResource(AREA, 1, {}, [...server[AREA]!.children, E1]);
    store.put(makeResource(AREA, 1, {}, server[AREA].children));
    store.put(makeResource(E1, 1, {}, [ITEM]));
    store.put(makeResource(ITEM, 1));
    server[ITEM] = makeResource(ITEM, 2);
    await sync.resync();
    await new Promise((resolve) => setTimeout(resolve, 0));
    expect(children.mock.calls.map(([id]) => id)).toEqual([AREA, E1]);
    // Only the bulk load's GET of the area.
    expect(gets.map(([id]) => id)).toEqual([AREA]);
    expect(store.get(ITEM)?.version).toBe(2);
  });

  it('does not overwrite a newer version that arrives during the bulk load', async () => {
    const { store, sync, children, server, ids } = await cellsMoved(MANY);
    const stale = ids.map((id) => makeResource(id, 2));
    children.mockImplementationOnce(async () => {
      store.put(makeResource(ids[0] as string, 3, { x: 'new' }));
      return stale;
    });
    await sync.resync();
    expect(store.get(ids[0] as string)?.version).toBe(3);
    expect(store.get(ids[1] as string)?.version).toBe(server[ids[1] as string]?.version);
  });

  it('holds back the checksum comparison while the bulk load runs', async () => {
    const { sync, children, versions, settle } = await cellsMoved(MANY);
    let resolveResolver: ((value: Resource[]) => void) | undefined;
    function release() {
      resolveResolver?.([]);
    }
    children.mockImplementationOnce(() => new Promise((resolve) => (resolveResolver = resolve)));
    const run = sync.resync();
    for (let i = 0; i < 3; i++) await settle();
    versions.mockClear();
    sync.handleChecksum('ffffffff');
    await settle();
    expect(versions).not.toHaveBeenCalled();
    release();
    await run;
  });
});

describe('AreaSync: reading several by id', () => {
  const ids = Array.from({ length: BY_ID_LIMIT + 3 }, (_, i) => cellId(i));

  async function sighted(present: string[]) {
    const server: Record<string, Resource> = { [AREA]: makeResource(AREA, 1) };
    const harness = setup(server);
    await harness.sync.load();
    harness.gets.length = 0;
    for (const id of present) server[id] = makeResource(id, 1);
    const changes = ids.map((id) => ({ id, resourceKind: 'cell', version: 1, created: true }));
    harness.sync.handleChanges({ changes });
    await harness.settle();
    return harness;
  }

  it('reads what one frame brings into sight in chunks, with no GET each', async () => {
    const { store, byId, gets } = await sighted(ids);
    expect(byId.mock.calls.map(([chunk]) => chunk.length)).toEqual([BY_ID_LIMIT, 3]);
    expect(gets).toEqual([]);
    expect(store.ids().length).toBe(ids.length + 1);
  });

  it('drops an id the answer leaves out, without an error', async () => {
    const { store, onError } = await sighted(ids.slice(1));
    expect(store.get(ids[0]!)).toBeUndefined();
    expect(store.ids().length).toBe(ids.length);
    expect(onError).not.toHaveBeenCalled();
  });

  it('drops a held resource the answer no longer has', async () => {
    const server: Record<string, Resource> = {
      [AREA]: makeResource(AREA, 1, {}, [E1, E2]),
      [E1]: makeResource(E1, 1),
      [E2]: makeResource(E2, 1),
    };
    const { store, sync, onError, settle } = setup(server);
    await sync.load();
    server[E2] = makeResource(E2, 5);
    delete server[E1];
    sync.handleChanges({ changes: [update(E1, 3), update(E2, 5)] });
    await settle();
    expect(store.get(E1)).toBeUndefined();
    expect(store.get(E2)?.version).toBe(5);
    expect(onError).not.toHaveBeenCalled();
  });

  it('reads the unknown children of a fetched area by id', async () => {
    const server: Record<string, Resource> = { [AREA]: makeResource(AREA, 1, {}, ids) };
    for (const id of ids) server[id] = makeResource(id, 1);
    const { store, sync, byId, settle } = setup(server);
    await sync.refresh([AREA]);
    await settle();
    expect(byId).toHaveBeenCalledTimes(2);
    expect(store.ids().length).toBe(ids.length + 1);
  });
});

describe('AreaSync: reload', () => {
  it('drops the area and loads it afresh, taking the reload logSeq', async () => {
    const server: Record<string, Resource> = {
      [AREA]: makeResource(AREA, 3, {}, [E1]),
      [E1]: makeResource(E1, 4),
    };
    const { store, sync } = setup(server);
    await sync.load();
    server[AREA] = makeResource(AREA, 9, {}, [E2]);
    server[E2] = makeResource(E2, 1);

    await sync.handleReload(30);

    expect(store.get(E1)).toBeUndefined();
    expect(store.get(AREA)?.version).toBe(9);
    expect(store.get(E2)?.version).toBe(1);
    expect(sync.logSeq).toBe(30);
  });
});
