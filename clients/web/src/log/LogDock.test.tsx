import { fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { useWindows } from '../windows/useWindows.ts';
import { WindowFrame } from '../windows/WindowFrame.tsx';
import { LogDock, useLogPlace } from './LogDock.tsx';
import { LogPanel } from './LogPanel.tsx';
import type { LogEntry } from './types.ts';

function dies(seq: number, name: string): LogEntry {
  const id = `entity:${name}`;
  return {
    ...{ seq, area: 'area:1', time: seq, kind: 'effect', cause: null, root: seq, draws: [] },
    ...{ resource: id, loggedEffect: { type: 'die', params: { target: id } }, changes: [] },
    ...{ category: 'game', type: 'death', level: 6 },
  };
}
const resources = new Map<string, Resource>(
  ['goblin', 'wolf'].map((name) => [
    `entity:${name}`,
    { id: `entity:${name}`, resourceKind: 'entity', version: 1, children: [], name },
  ]),
);
const log = { entries: [dies(1, 'goblin'), dies(2, 'wolf')], resources };

function Page() {
  const windows = useWindows();
  const place = useLogPlace(windows);
  return (
    <>
      <LogDock place={place} log={log} error={null} />
      <button type="button" onClick={place.toggle}>
        Key
      </button>
      {place.expanded && (
        <WindowFrame name="log" title="Log" windows={windows} onClose={() => windows.close('log')}>
          <LogPanel {...log} />
        </WindowFrame>
      )}
    </>
  );
}

function press(name: string) {
  fireEvent.click(screen.getByRole('button', { name }));
}
function lines(scope: HTMLElement = document.body) {
  return [...scope.querySelectorAll('.log-text')].map((line) => line.textContent);
}
const BOTH = ['the goblin dies!', 'the wolf dies!'];

afterEach(() => vi.restoreAllMocks());

describe('the log under the actions', () => {
  it('is only the narrative, and can be hidden, which the browser remembers', () => {
    const { unmount } = render(<Page />);
    expect(lines()).toEqual(BOTH);
    expect(screen.queryByRole('tab')).toBeNull();
    press('Hide');
    expect(lines()).toEqual([]);
    unmount();
    render(<Page />);
    expect(lines()).toEqual([]);
    press('Key');
    expect(lines()).toEqual(BOTH);
  });

  it('expands into a window with its tabs and a search, and comes back when that closes', () => {
    render(<Page />);
    press('Expand');
    const large = screen.getByRole('region', { name: 'Log' });
    expect(within(large).getAllByRole('tab')).toHaveLength(5);
    expect(lines()).toEqual(BOTH); // only there
    fireEvent.change(screen.getByRole('searchbox'), { target: { value: 'WOLF' } });
    expect(lines()).toEqual(['the wolf dies!']);
    fireEvent.change(screen.getByRole('searchbox'), { target: { value: 'troll' } });
    expect(screen.getByText('Nothing says that.')).toBeInTheDocument();
    press('Close Log');
    expect(lines()).toEqual(BOTH);
    expect(screen.queryByRole('tab')).toBeNull();
  });
});

describe('the log in a browser window of its own', () => {
  function fakeWindow() {
    const other = document.implementation.createHTMLDocument();
    class CSSStyleSheet {
      replaceSync = vi.fn();
    }
    const popup = {
      ...{ document: other, CSSStyleSheet },
      ...{ closed: false, focus: vi.fn(), close: vi.fn() },
    };
    vi.spyOn(window, 'open').mockReturnValue(popup as unknown as Window);
    return popup;
  }

  it('is drawn there and no longer here, and goes with the page', () => {
    const popup = fakeWindow();
    const { container, unmount } = render(<Page />);
    press('Own window');
    expect(lines(container)).toEqual([]);
    expect(lines(popup.document.body)).toEqual(BOTH);
    press('Key');
    expect(popup.focus).toHaveBeenCalledOnce();
    unmount();
    expect(popup.close).toHaveBeenCalled();
  });

  it('is here again once the user has closed it', async () => {
    const popup = fakeWindow();
    const { container } = render(<Page />);
    press('Own window');
    popup.closed = true;
    await screen.findByRole('button', { name: 'Own window' });
    expect(lines(container)).toEqual(BOTH);
  });

  it('stays here when the browser refuses it', () => {
    vi.spyOn(window, 'open').mockReturnValue(null);
    const { container } = render(<Page />);
    press('Own window');
    expect(lines(container)).toEqual(BOTH);
  });
});
