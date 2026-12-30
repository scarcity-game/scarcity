import { createContext, useContext, type ReactNode } from 'react';
import { createPortal } from 'react-dom';

/** The place in the app's header for a page's own bar; null until the header is there. */
export const PageBarContext = createContext<HTMLElement | null>(null);

/** What a page shows in the app's header, so that it needs no bar of its own. */
export function PageBar({ children }: { children: ReactNode }) {
  const slot = useContext(PageBarContext);
  return slot && createPortal(children, slot);
}
