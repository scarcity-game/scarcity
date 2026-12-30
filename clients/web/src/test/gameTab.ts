import { fireEvent, render, screen, within } from '@testing-library/react';
import type { ReactElement } from 'react';

/** Expands an area page's log and opens its Game tab: the log in full (it opens on Narrative). Returns its window. */
export function openGameTab(): HTMLElement {
  fireEvent.click(screen.getByRole('button', { name: 'Expand Log' }));
  fireEvent.click(screen.getByRole('tab', { name: 'Game' }));
  return screen.getByRole('region', { name: 'Log' });
}

/** Renders a `LogPanel` with its Game tab open. */
export function renderGameLog(panel: ReactElement) {
  const view = render(panel);
  fireEvent.click(within(view.container).getByRole('tab', { name: 'Game' }));
  return view;
}
