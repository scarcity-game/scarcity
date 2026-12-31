// Takes each pan, zoom, follow frame and resize to what leans, which sets its own DOM nodes: nothing is drawn anew
// by React for it, and it is all in place before the browser paints.
import {
  createContext,
  useContext,
  useLayoutEffect,
  useRef,
  useState,
  type RefObject,
} from 'react';
import { leanViewOf, type LeanView, type Size } from './lean.ts';
import type { Box } from './viewport.ts';

type Draw = (view: LeanView) => void;

export interface LeanStore {
  set: (view: LeanView) => void;
  /** Draws now, when the view is known, and at each change of it; returns how to stop. */
  subscribe: (draw: Draw) => () => void;
}

function createStore(): LeanStore {
  let view: LeanView | undefined;
  const draws = new Set<Draw>();
  return {
    set(next) {
      if (view && view.s === next.s && view.c.x === next.c.x && view.c.y === next.c.y) return;
      view = next;
      for (const draw of draws) draw(next);
    },
    subscribe(draw) {
      draws.add(draw);
      if (view) draw(view);
      return () => draws.delete(draw);
    },
  };
}

export const LeanContext = createContext<LeanStore>(createStore());

/** The lean of the map whose `svg` shows `box`. */
export function useLeanStore(svg: RefObject<SVGSVGElement | null>, box: Box): LeanStore {
  const [store] = useState(createStore);
  const size = useRef<Size | null>(null);
  const shown = useRef(box);
  useLayoutEffect(() => {
    shown.current = box;
    store.set(leanViewOf(box, size.current));
  });
  useLayoutEffect(() => {
    const node = svg.current!;
    // Of the element's own window, which need not be the one the script runs in.
    const Observer = node.ownerDocument.defaultView?.ResizeObserver;
    if (!Observer) return;
    // Told before the first paint, and after each layout that changed the size, before it is painted.
    const observer = new Observer(([entry]) => {
      size.current = entry!.contentRect;
      store.set(leanViewOf(shown.current, size.current));
    });
    observer.observe(node);
    return () => observer.disconnect();
  }, [store, svg]);
  return store;
}

/** Keeps the DOM as `draw` has it for the view now; `draw` must be stable while what it draws is. */
export function useLeaning(draw: Draw): void {
  const store = useContext(LeanContext);
  useLayoutEffect(() => store.subscribe(draw), [store, draw]);
}
