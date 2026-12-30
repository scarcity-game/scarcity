import { fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { fakePopup } from '../test/fakePopup.ts';
import { useWindows } from './useWindows.ts';
import { WindowFrame } from './WindowFrame.tsx';

function Page() {
  const windows = useWindows();
  return (
    <>
      <button type="button" onClick={() => windows.toggle({ kind: 'skills' })}>
        Key
      </button>
      {windows.isOpen({ kind: 'skills' }) && (
        <WindowFrame
          {...{ name: 'skills', title: 'Skills', windows }}
          onClose={() => windows.close('skills')}
        >
          swords
        </WindowFrame>
      )}
    </>
  );
}

function press(name: string) {
  fireEvent.click(screen.getByRole('button', { name }));
}
function frame() {
  return screen.queryByRole('region', { name: 'Skills' });
}

afterEach(() => {
  vi.restoreAllMocks();
  localStorage.clear();
});

describe('a window', () => {
  it('is expanded over the page, put back in its column, and closed', () => {
    render(<Page />);
    press('Key');
    expect(frame()).not.toHaveClass('floating');
    press('Expand Skills');
    expect(frame()).toHaveClass('floating');
    press('Put Skills back');
    expect(frame()).not.toHaveClass('floating');
    press('Close Skills');
    expect(frame()).toBeNull();
  });

  it('is only in its browser window, comes to the front by its key, and is back once that is closed', async () => {
    const popup = fakePopup();
    render(<Page />);
    press('Key');
    press('Skills in its own browser window');
    expect(frame()).toBeNull();
    expect(popup.document.body.textContent).toBe('swords');
    press('Key');
    expect(popup.focus).toHaveBeenCalledOnce();
    popup.closed = true;
    expect(await screen.findByRole('region', { name: 'Skills' })).toHaveTextContent('swords');
  });
});
