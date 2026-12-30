import { fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router';
import { beforeEach, describe, expect, it } from 'vitest';
import { PREFS } from './catalogue.ts';
import { MESSAGE_TYPES } from './messages.ts';
import { PreferencesLink, PreferencesPage } from './PreferencesPage.tsx';
import { readPreference } from './store.ts';

function renderApp(start = '/somewhere?x=1') {
  return render(
    <MemoryRouter initialEntries={[start]}>
      <PreferencesLink />
      <Routes>
        <Route path="/preferences" element={<PreferencesPage />} />
        <Route path="*" element={<p>elsewhere</p>} />
      </Routes>
    </MemoryRouter>,
  );
}
function open() {
  fireEvent.click(screen.getByRole('link', { name: 'Preferences' }));
}
function tab(name: string) {
  return screen.getByRole('tab', { name });
}

describe('PreferencesPage', () => {
  beforeEach(() => window.localStorage.clear());

  it('opens on General with every option off, and Back returns to where the link was clicked', () => {
    renderApp();
    open();
    expect(screen.getByRole('heading', { name: 'Preferences', level: 1 })).toBeInTheDocument();
    expect(tab('General')).toHaveAttribute('aria-selected', 'true');
    expect(screen.getByRole('checkbox', { name: 'Skip animations when behind' })).not.toBeChecked();
    expect(screen.getByRole('group', { name: 'Map' })).toBeInTheDocument();
    fireEvent.click(tab('Messages'));
    fireEvent.click(screen.getByRole('link', { name: 'Back' }));
    expect(screen.getByText('elsewhere')).toBeInTheDocument();
  });

  it('offers an animation duration per advance, 500 ms by default, and applies and remembers a choice', () => {
    renderApp('/preferences');
    const select = screen.getByRole('combobox', { name: /Animation duration/ });
    expect(select).toHaveValue('500');
    expect(
      within(select)
        .getAllByRole('option')
        .map((option) => option.textContent),
    ).toEqual(['250 ms', '500 ms', '1 s', '2 s', 'Off (skip)']);
    fireEvent.change(select, { target: { value: '0' } });
    expect(readPreference(PREFS.animationDuration)).toBe(0);
    expect(window.localStorage.getItem('scarcity.animationDuration.v1')).toBe('0');
    fireEvent.change(select, { target: { value: '2000' } });
    expect(readPreference(PREFS.animationDuration)).toBe(2000);
    fireEvent.change(select, { target: { value: '500' } });
    expect(window.localStorage.getItem('scarcity.animationDuration.v1')).toBeNull();
    expect(readPreference(PREFS.animationDuration)).toBe(500);
  });

  it('does not read an old speed multiplier as a duration', () => {
    window.localStorage.setItem('scarcity.animationSpeed.v1', '4');
    renderApp('/preferences');
    expect(readPreference(PREFS.animationDuration)).toBe(500);
  });

  it('Back goes to the start when the page was opened directly', () => {
    renderApp('/preferences');
    expect(screen.getByRole('link', { name: 'Back' })).toHaveAttribute('href', '/');
  });

  it('remembers a General choice', () => {
    renderApp('/preferences');
    fireEvent.click(screen.getByRole('checkbox', { name: 'Show floor cells' }));
    expect(readPreference(PREFS.showFloorCells)).toBe(true);
    expect(window.localStorage.getItem(PREFS.showFloorCells.storageKey)).toBe('true');
  });

  it('switches tabs with the arrow keys, and keeps the tab in the URL', () => {
    renderApp('/preferences?tab=messages');
    expect(tab('Messages')).toHaveAttribute('aria-selected', 'true');
    fireEvent.keyDown(tab('Messages'), { key: 'ArrowLeft' });
    expect(tab('Keys')).toHaveAttribute('aria-selected', 'true');
    expect(tab('Keys')).toHaveFocus();
  });

  it('Keys: a press sets a key, and the command that had it is left without', () => {
    renderApp('/preferences?tab=keys');
    fireEvent.click(screen.getByRole('button', { name: 'Key for Strike: S' }));
    fireEvent.keyDown(screen.getByRole('button', { name: /^Key for Strike/ }), { key: 't' });
    expect(screen.getByRole('button', { name: 'Key for Strike: T' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Key for Throw: none' })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Reset all keys' }));
    expect(screen.getByRole('button', { name: 'Key for Throw: T' })).toBeInTheDocument();
    expect(window.localStorage.getItem('scarcity.keys.v1')).toBeNull();
  });

  it('Keys: Esc and the arrows are never a command’s', () => {
    renderApp('/preferences?tab=keys');
    const strike = screen.getByRole('button', { name: 'Key for Strike: S' });
    fireEvent.click(strike);
    fireEvent.keyDown(strike, { key: 'ArrowUp' });
    expect(strike).toHaveTextContent('Press a key');
    fireEvent.keyDown(strike, { key: 'Escape' });
    expect(screen.getByRole('button', { name: 'Key for Strike: S' })).toBeInTheDocument();
  });

  it('Messages: a minimum level per category, default 5, stored only when changed', () => {
    renderApp('/preferences?tab=messages');
    const game = within(screen.getByRole('group', { name: 'Game' }));
    const level = game.getByRole('combobox', { name: /Minimum level/ });
    expect(level).toHaveValue('5');
    fireEvent.change(level, { target: { value: '2' } });
    expect(window.localStorage.getItem('scarcity.minLevel.game.v1')).toBe('2');
    fireEvent.change(level, { target: { value: '5' } });
    expect(window.localStorage.getItem('scarcity.minLevel.game.v1')).toBeNull();
    expect(within(screen.getByRole('group', { name: 'OOC' })).getAllByRole('option')).toHaveLength(
      12,
    );
  });

  it('Messages: lists every type under its category with a sample', () => {
    renderApp('/preferences?tab=messages');
    for (const messageType of MESSAGE_TYPES) {
      expect(
        screen.getByTestId(`sample-light-${messageType.category}-${messageType.id}`),
      ).toBeInTheDocument();
    }
    expect(
      within(screen.getByRole('group', { name: 'Server' })).getByText('System'),
    ).toBeInTheDocument();
  });

  it('General: the kinds to pick up are chosen one by one, and remembered', () => {
    renderApp('/preferences');
    const kinds = within(screen.getByRole('group', { name: 'Pick up in passing' }));
    expect(kinds.getByLabelText('Potions')).toBeChecked();
    fireEvent.click(kinds.getByLabelText('Potions'));
    fireEvent.click(kinds.getByLabelText('Armour and shields'));
    expect(kinds.getByLabelText('Potions')).not.toBeChecked();
    expect(JSON.parse(localStorage.getItem('scarcity.pickUp.v1')!)).toEqual([
      'throwable',
      'jewellery',
      'armour',
    ]);
  });

  it('Messages: a colour change shows in the sample, is stored, and Reset removes it', () => {
    renderApp('/preferences?tab=messages');
    const sample = screen.getByTestId('sample-dark-game-death');
    const reset = screen.getByRole('button', { name: 'Reset Death colours, dark' });
    expect(reset).toBeDisabled();
    fireEvent.change(screen.getByLabelText('Death text colour, dark'), {
      target: { value: '#00ff00' },
    });
    expect(sample).toHaveStyle({ color: '#00ff00' });
    expect(screen.getByTestId('sample-light-game-death')).toHaveStyle({ color: '#ffffff' });
    const key = 'scarcity.messageColours.dark.game.death.v2';
    expect(JSON.parse(window.localStorage.getItem(key)!)).toEqual({
      fg: '#00ff00',
      bg: '#991b1b',
    });
    fireEvent.click(reset);
    expect(window.localStorage.getItem(key)).toBeNull();
    expect(sample).toHaveStyle({ color: '#ffffff' });
  });

  it('Messages: choosing the default colours again stores nothing', () => {
    renderApp('/preferences?tab=messages');
    const fg = screen.getByLabelText('Death text colour, dark');
    fireEvent.change(fg, { target: { value: '#00ff00' } });
    fireEvent.change(fg, { target: { value: '#ffffff' } });
    expect(window.localStorage.getItem('scarcity.messageColours.dark.game.death.v2')).toBeNull();
  });
});
