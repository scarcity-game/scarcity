import { act, fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { messageColours } from '../prefs/messages.ts';
import { reportClientMessage } from './clientMessages.ts';
import { LogPanel } from './LogPanel.tsx';
import type { LogEntry } from './types.ts';

const SERVER_ENTRY: LogEntry = {
  seq: 1,
  area: 'area:a',
  time: 1,
  wallTime: '2026-11-28T10:00:05.000Z',
  kind: 'effect',
  category: 'client',
  type: 'rest-error',
  level: 8,
  cause: null,
  root: 1,
  resource: null,
  draws: [],
  changes: [],
};

function showClientTab(entries: LogEntry[] = []) {
  render(<LogPanel entries={entries} resources={new Map()} />);
  fireEvent.click(screen.getByRole('tab', { name: 'Client' }));
}

function rows() {
  return Array.from(document.querySelectorAll('.log-entry'));
}

describe('the Client tab', () => {
  it('shows the empty state with no messages', () => {
    showClientTab();
    expect(screen.getByText('No Client messages yet.')).toBeInTheDocument();
  });

  it('shows messages as they are reported, in their colours, not selectable', () => {
    showClientTab();
    act(() => reportClientMessage('ws-error', 9, 'The subscriptions socket closed'));
    act(() => reportClientMessage('connection', 5, 'live again'));
    expect(rows().map((row) => row.getAttribute('data-type'))).toEqual(['ws-error', 'connection']);
    const { fg, bg } = messageColours('client', 'ws-error');
    expect(rows()[0]).toHaveStyle({ color: fg, backgroundColor: bg });
    expect(rows()[0]).not.toHaveAttribute('tabindex');
    expect(rows()[0]).toHaveTextContent('L9');
    expect(rows()[0]).toHaveTextContent('The subscriptions socket closed');
  });

  it('hides messages under the minimum level and says how many', () => {
    showClientTab();
    act(() => reportClientMessage('connection', 3, 'quiet'));
    act(() => reportClientMessage('rest-error', 8, 'loud'));
    expect(rows()).toHaveLength(1);
    expect(screen.getByText('1 hidden')).toBeInTheDocument();
    fireEvent.change(screen.getByRole('combobox', { name: 'Minimum level, Client' }), {
      target: { value: '0' },
    });
    expect(rows()).toHaveLength(2);
  });

  it('merges client messages with log entries of the category by wall time', () => {
    showClientTab([SERVER_ENTRY]);
    act(() => reportClientMessage('rest-error', 8, 'before', new Date('2026-11-28T10:00:01Z')));
    act(() => reportClientMessage('rest-error', 8, 'after', new Date('2026-11-28T10:00:09Z')));
    const order = rows().map(
      (row) => row.getAttribute('data-seq') ?? row.textContent?.match(/before|after/)?.[0],
    );
    expect(order).toEqual(['before', '1', 'after']);
  });
});
