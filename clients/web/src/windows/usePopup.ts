import { useCallback, useEffect, useState } from 'react';

/** How often a browser window of ours is looked at: a closed one tells nobody reliably. */
const CLOSED_CHECK_MS = 500;

/** The page's styles as text. */
function stylesOfPage(): string {
  return [...document.styleSheets]
    .flatMap((sheet) => [...sheet.cssRules])
    .map((rule) => rule.cssText)
    .join('\n');
}

/**
 * Gives another window this page's styles. As a constructed sheet: the window has this page's content security policy
 * (`security-headers.conf`), which allows no `<style>`, and a copied link doesn't load in a page without an address.
 */
function dress(popup: Window & typeof globalThis): void {
  const sheet = new popup.CSSStyleSheet();
  sheet.replaceSync(stylesOfPage());
  popup.document.adoptedStyleSheets = [sheet];
}

export interface Popup {
  /** Where to draw in it, by a portal; null while there is none. */
  body: HTMLElement | null;
  /** Opens it, or brings it to the front. From a click only: else the browser refuses it. */
  open: () => void;
}

/**
 * A browser window of its own, which this page draws in: it needs no connection of its own, and goes with the page. Null
 * again once the user has closed it, and when the browser refuses it.
 */
export function usePopup(name: string, title: string): Popup {
  const [popup, setPopup] = useState<Window | null>(null);
  const open = useCallback(() => {
    if (popup && !popup.closed) return popup.focus();
    const opened = window.open('', name, 'popup,width=640,height=760');
    if (!opened) return;
    // One left from before a reload has the old page's content.
    opened.document.head.replaceChildren();
    opened.document.body.replaceChildren();
    opened.document.title = title;
    opened.document.body.className = 'popup';
    dress(opened as Window & typeof globalThis);
    setPopup(opened);
  }, [popup, name, title]);
  useEffect(() => {
    if (!popup) return;
    const check = setInterval(() => {
      if (popup.closed) setPopup(null);
    }, CLOSED_CHECK_MS);
    function close() {
      popup?.close();
    }
    window.addEventListener('pagehide', close);
    return () => {
      clearInterval(check);
      window.removeEventListener('pagehide', close);
      close();
    };
  }, [popup]);
  return { body: popup && popup.document.body, open };
}
