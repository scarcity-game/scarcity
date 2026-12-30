import { useCallback, useEffect, useMemo, useRef, useState } from 'react';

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

/** An empty browser window that looks like this page; null when the browser refuses it. */
function openPopup(key: string, title: string): Window | null {
  const opened = window.open(
    '',
    `scarcity-${key.replace(/\W+/g, '-')}`,
    'popup,width=560,height=760',
  );
  if (!opened) return null;
  // One left from before a reload has the old page's content.
  opened.document.head.replaceChildren();
  opened.document.body.replaceChildren();
  opened.document.title = `${title} - Scarcity`;
  opened.document.body.className = 'popup';
  dress(opened as Window & typeof globalThis);
  return opened;
}

export interface Popups {
  /** Where to draw what `key` shows, by a portal; null while it has no browser window of its own. */
  popupOf: (key: string) => HTMLElement | null;
  /** Gives it one. From a click only: else the browser refuses it. */
  popOut: (key: string, title: string) => void;
  /** Brings its browser window to the front; false when it has none. */
  focus: (key: string) => boolean;
  closePopup: (key: string) => void;
}

type OpenPopups = ReadonlyMap<string, Window>;

/** Closes them all with the page. */
function useCloseWithPage(latest: { current: OpenPopups }): void {
  useEffect(() => {
    function closeAll() {
      for (const popup of latest.current.values()) popup.close();
    }
    window.addEventListener('pagehide', closeAll);
    return () => {
      window.removeEventListener('pagehide', closeAll);
      closeAll();
    };
  }, [latest]);
}

/** What can be done with the open `popups`; `keep` takes what is open then. */
function popupsOver(popups: OpenPopups, keep: (now: OpenPopups) => void): Popups {
  function focus(key: string) {
    const popup = popups.get(key);
    if (!popup || popup.closed) return false;
    popup.focus();
    return true;
  }
  return {
    focus,
    popupOf: (key) => popups.get(key)?.document.body ?? null,
    popOut(key, title) {
      const opened = focus(key) ? null : openPopup(key, title);
      if (opened) keep(new Map([...popups, [key, opened]]));
    },
    closePopup(key) {
      popups.get(key)?.close();
      if (popups.has(key)) keep(new Map([...popups].filter(([each]) => each !== key)));
    },
  };
}

/**
 * Browser windows which this page draws in: they need no connection of their own, and go with the page. What is in one is
 * back in the page once the user has closed it.
 */
export function usePopups(): Popups {
  const latest = useRef<OpenPopups>(new Map());
  const [popups, setPopups] = useState(latest.current);
  const keep = useCallback((now: OpenPopups) => {
    latest.current = now;
    setPopups(now);
  }, []);
  useCloseWithPage(latest);
  useEffect(() => {
    if (popups.size === 0) return;
    const check = setInterval(() => {
      const left = [...popups].filter(([, popup]) => !popup.closed);
      if (left.length < popups.size) keep(new Map(left));
    }, CLOSED_CHECK_MS);
    return () => clearInterval(check);
  }, [popups, keep]);
  return useMemo(() => popupsOver(popups, keep), [popups, keep]);
}
