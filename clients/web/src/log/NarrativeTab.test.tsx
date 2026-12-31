import { fireEvent, render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { LogPanel } from './LogPanel.tsx';
import type { LogEntry } from './types.ts';

const ME = 'entity:me';
const GOBLIN = 'entity:goblin';
const CORPSE = 'entity:corpse';

function entity(id: string, name: string, keys: Record<string, unknown> = {}): Resource {
  return {
    ...{ id, resourceKind: 'entity', version: 1, children: [], entityKind: 'mob', name },
    ...{ position: { x: 1, y: 0 }, radius: 0.25, damageable: true, hp: 5, ...keys },
  };
}
const me = entity(ME, 'alice', {
  ...{ entityKind: 'player', controller: { kind: 'user', sub: 'user-1' } },
  ...{ position: { x: 0, y: 0 } },
});
const corpse = entity(CORPSE, 'goblin corpse', { entityKind: 'fixed', damageable: false });

function effect(seq: number, type: string, extra: Partial<LogEntry>): LogEntry {
  return {
    ...{ seq, area: 'area:a', time: seq, kind: 'effect', cause: null, root: seq, resource: null },
    ...{ draws: [], changes: [], level: 1, loggedEffect: { type, params: { target: GOBLIN } } },
    ...extra,
  };
}
const goblin = { ...entity(GOBLIN, 'goblin') };
const entries: LogEntry[] = [
  effect(1, 'damage', {
    result: { hpBefore: 5, hpAfter: 0 },
    changes: [{ id: GOBLIN, type: 'entity', op: 'changed', state: goblin }],
  }),
  effect(2, 'die', {
    result: { corpse: CORPSE },
    changes: [{ id: GOBLIN, type: 'entity', op: 'destroyed' }],
  }),
];

const onSelect = vi.fn();
const onSelectEntity = vi.fn();
const onHighlight = vi.fn();

function show(currentSeq: number | null = null) {
  const resources = new Map([me, corpse].map((each) => [each.id, each]));
  render(
    <LogPanel
      {...{ entries, resources, currentSeq, onSelect, onSelectEntity, onHighlight }}
      userId="user-1"
    />,
  );
}
function lines() {
  return [...document.querySelectorAll('.log-entry')];
}

beforeEach(() => vi.clearAllMocks());

describe('the Narrative tab', () => {
  it('tells the log as sentences, whatever the level, with no kind, level or draw', () => {
    show();
    expect(lines().map((line) => line.querySelector('.log-text')?.textContent)).toEqual([
      'the goblin takes 5 damage, 0 hp left',
      'the goblin dies!',
    ]);
    expect(document.querySelector('.log-kind, .log-level, .log-draws')).toBeNull();
    expect(screen.queryByRole('combobox')).toBeNull();
  });

  it('has the exact value behind each rounded number', () => {
    const result = { hpBefore: 6, hpAfter: 2.799994, taken: 3.200006 };
    const skill = { type: 'raise-skill', params: { entity: ME, skill: 'swords' } };
    const told = [
      effect(1, 'damage', { result, loggedEffect: { type: 'damage', params: { target: ME } } }),
      effect(2, 'raise-skill', { result: { level: 2.040001 }, loggedEffect: skill }),
    ];
    render(<LogPanel entries={told} resources={new Map([[ME, me]])} userId="user-1" />);
    expect(screen.getByText('3.2')).toHaveAttribute('title', '3.200006');
    expect(screen.getByText('2.8')).toHaveAttribute('title', '2.799994');
    expect(screen.getByText('2.04')).toHaveAttribute('title', '2.040001');
  });

  it("selects and rings the corpse by a dead creature's name", () => {
    show();
    fireEvent.click(screen.getAllByRole('button', { name: 'goblin' })[1]!);
    expect(onSelectEntity).toHaveBeenCalledWith(CORPSE);
    expect(onSelect).not.toHaveBeenCalled();
    fireEvent.mouseOver(lines()[1]!);
    expect(onHighlight).toHaveBeenLastCalledWith(CORPSE);
  });

  it('has no button for a name with nothing left to show', () => {
    render(<LogPanel entries={entries} resources={new Map([[ME, me]])} {...{ onSelectEntity }} />);
    expect(lines()[1]).toHaveTextContent('the goblin dies!');
    expect(screen.queryByRole('button', { name: 'goblin' })).toBeNull();
  });

  it('marks the entry of a replay, and goes to the one clicked', () => {
    show(2);
    expect(lines().map((line) => line.getAttribute('aria-current'))).toEqual([null, 'true']);
    fireEvent.click(lines()[0]!);
    expect(onSelect).toHaveBeenCalledWith(1);
  });

  it('says so when there is nothing to tell', () => {
    render(<LogPanel entries={[]} resources={new Map()} />);
    expect(screen.getByText('Nothing has happened yet.')).toBeInTheDocument();
  });
});
