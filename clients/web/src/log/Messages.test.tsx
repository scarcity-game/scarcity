import { fireEvent, render, screen, within } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { minLevelPreference } from '../prefs/messages.ts';
import { readPreference } from '../prefs/store.ts';
import { renderGameLog } from '../test/gameTab.ts';
import { LogPanel } from './LogPanel.tsx';
import type { LogEntry } from './types.ts';

function entry(seq: number, extra: Partial<LogEntry> = {}): LogEntry {
  return {
    seq,
    area: 'area:a',
    time: 10 + seq,
    kind: 'effect',
    cause: null,
    root: seq,
    resource: null,
    draws: [],
    changes: [],
    ...extra,
  };
}

const LEVELS: LogEntry[] = [
  entry(1, { level: 1, type: 'wait' }),
  entry(2),
  entry(3, { level: 3, type: 'movement' }),
  entry(4, { level: 5, type: 'attack' }),
  entry(5, { level: 9, type: 'death' }),
  entry(6, { category: 'client', type: 'rest-error', level: 8 }),
];

function show(entries: LogEntry[], extra: Partial<Parameters<typeof LogPanel>[0]> = {}) {
  return renderGameLog(<LogPanel entries={entries} resources={new Map()} {...extra} />);
}

function seqs() {
  return Array.from(document.querySelectorAll('.log-entry')).map((li) =>
    li.getAttribute('data-seq'),
  );
}

function minLevel(label: string) {
  return screen.getByRole('combobox', { name: `Minimum level, ${label}` });
}

describe('Messages panel', () => {
  it('is named Messages, has a tab per category and the narrative, and opens on Narrative', () => {
    render(<LogPanel entries={LEVELS} resources={new Map()} />);
    expect(screen.getByRole('region', { name: 'Messages' })).toBeInTheDocument();
    const tabs = screen.getAllByRole('tab').map((tab) => tab.textContent);
    expect(tabs).toEqual(['Game', 'Narrative', 'Client', 'Server', 'OOC']);
    expect(screen.getByRole('tab', { name: 'Narrative' })).toHaveAttribute('aria-selected', 'true');
    expect(screen.getByRole('tabpanel', { name: 'Narrative' })).toBeInTheDocument();
  });

  it('shows a tab only its category, reading a missing category as game', () => {
    show(LEVELS);
    fireEvent.change(minLevel('Game'), { target: { value: '0' } });
    expect(seqs()).toEqual(['1', '2', '3', '4', '5']);
    fireEvent.click(screen.getByRole('tab', { name: 'Client' }));
    expect(minLevel('Client')).toHaveValue('5');
    fireEvent.change(minLevel('Client'), { target: { value: '0' } });
    expect(seqs()).toEqual(['6']);
  });

  it('shows an empty state for a category with no messages', () => {
    show(LEVELS);
    fireEvent.click(screen.getByRole('tab', { name: 'Server' }));
    expect(screen.getByText('No Server messages yet.')).toBeInTheDocument();
    expect(screen.getByText('None hidden')).toBeInTheDocument();
  });
});

describe('minimum level', () => {
  it('defaults to 5, hides rows under it and says how many', () => {
    show(LEVELS);
    expect(minLevel('Game')).toHaveValue('5');
    expect(seqs()).toEqual(['4', '5']);
    expect(screen.getByText('3 hidden')).toBeInTheDocument();
  });

  it('shows rows from the chosen level up, and everything at 0', () => {
    show(LEVELS);
    fireEvent.change(minLevel('Game'), { target: { value: '3' } });
    expect(seqs()).toEqual(['3', '4', '5']);
    expect(screen.getByText('2 hidden')).toBeInTheDocument();
    fireEvent.change(minLevel('Game'), { target: { value: '0' } });
    expect(seqs()).toEqual(['1', '2', '3', '4', '5']);
    expect(screen.getByText('None hidden')).toBeInTheDocument();
  });

  it('is saved per category, to the preference', () => {
    show(LEVELS);
    fireEvent.change(minLevel('Game'), { target: { value: '2' } });
    expect(readPreference(minLevelPreference('game'))).toBe(2);
    expect(readPreference(minLevelPreference('client'))).toBe(5);
    fireEvent.click(screen.getByRole('tab', { name: 'Client' }));
    expect(minLevel('Client')).toHaveValue('5');
    fireEvent.change(minLevel('Client'), { target: { value: '7' } });
    expect(readPreference(minLevelPreference('client'))).toBe(7);
    expect(readPreference(minLevelPreference('game'))).toBe(2);
  });

  it('starts from the stored preference', () => {
    window.localStorage.setItem('scarcity.minLevel.game.v1', '3');
    show(LEVELS);
    expect(minLevel('Game')).toHaveValue('3');
    expect(seqs()).toEqual(['3', '4', '5']);
  });

  it('says when every message is hidden', () => {
    show(LEVELS.slice(0, 2));
    expect(screen.getByText('Every Game message is under the minimum level.')).toBeInTheDocument();
    expect(screen.getByText('2 hidden')).toBeInTheDocument();
  });
});

describe('rows', () => {
  it('are coloured by their type and say their level in text', () => {
    show(LEVELS);
    const death = document.querySelector('[data-seq="5"]') as HTMLElement;
    expect(death.style.backgroundColor).toBe('light-dark(rgb(153, 27, 27), rgb(153, 27, 27))');
    expect(within(death).getByText('L9')).toBeInTheDocument();
  });

  it('read a missing type as event and a missing level as 2', () => {
    show(LEVELS);
    fireEvent.change(minLevel('Game'), { target: { value: '0' } });
    const plain = document.querySelector('[data-seq="2"]') as HTMLElement;
    expect(plain.style.color).toBe('light-dark(rgb(55, 65, 81), rgb(209, 213, 219))');
    expect(within(plain).getByText('L2')).toBeInTheDocument();
  });

  it('use the colours the player chose, in the mode they chose them for', () => {
    window.localStorage.setItem(
      'scarcity.messageColours.dark.game.death.v2',
      JSON.stringify({ fg: '#000000', bg: '#ffff00' }),
    );
    show(LEVELS);
    const { style } = document.querySelector('[data-seq="5"]') as HTMLElement;
    expect(style.color).toBe('light-dark(rgb(255, 255, 255), rgb(0, 0, 0))');
    expect(style.backgroundColor).toBe('light-dark(rgb(153, 27, 27), rgb(255, 255, 0))');
  });
});

describe('a cause link to a hidden entry', () => {
  const chain: LogEntry[] = [
    entry(1, { level: 1, time: 10, kind: 'action-start', actionInProgress: { type: 'wait' } }),
    entry(2, { level: 7, time: 30, cause: 1, root: 1, type: 'damage' }),
  ];

  it('shows the entry and selects it', () => {
    const onSelect = vi.fn();
    show(chain, { onSelect });
    expect(seqs()).toEqual(['2']);
    expect(screen.getByText('1 hidden')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Go to its cause/ }));
    expect(onSelect).toHaveBeenCalledWith(1);
    expect(seqs()).toEqual(['1', '2']);
    expect(screen.getByText('None hidden')).toBeInTheDocument();
  });

  it('is hidden again when the minimum level changes', () => {
    show(chain, { onSelect: vi.fn() });
    fireEvent.click(screen.getByRole('button', { name: /Go to its cause/ }));
    fireEvent.change(minLevel('Game'), { target: { value: '6' } });
    expect(seqs()).toEqual(['2']);
  });

  it('shows the replay entry whatever its level', () => {
    show(chain, { onSelect: vi.fn(), currentSeq: 1 });
    expect(seqs()).toEqual(['1', '2']);
    expect(document.querySelector('[data-seq="1"]')).toHaveAttribute('aria-current', 'true');
  });
});
