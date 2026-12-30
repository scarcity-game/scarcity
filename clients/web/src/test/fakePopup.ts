import { vi } from 'vitest';

/** What `window.open` gives from now on: a window with a document of its own, to look into. */
export function fakePopup() {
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
