import { fireEvent, render, screen, within } from '@testing-library/react';
import type { ReactElement } from 'react';

/** Opens the Messages panel's Game tab: the log in full (the panel opens on Narrative). */
export function openGameTab(): void {
  fireEvent.click(screen.getByRole('tab', { name: 'Game' }));
}

/** Renders a `LogPanel` with its Game tab open. */
export function renderGameLog(panel: ReactElement) {
  const view = render(panel);
  fireEvent.click(within(view.container).getByRole('tab', { name: 'Game' }));
  return view;
}
