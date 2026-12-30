import { useCallback, useEffect, useState, type RefObject } from 'react';
import type { Anchor } from './HoverCard.tsx';

/** The selected resource and the hovered mark: view state of one area page. */
export interface Selection {
  selectedId: string | null;
  select: (id: string | null) => void;
  hover: { id: string; anchor: Anchor } | null;
  onHover: (id: string | null, mark: Element | null) => void;
}

/** Where `mark` is inside the element that holds the map and its card. */
export function anchorOf(mark: Element, map: Element): Anchor {
  const markRect = mark.getBoundingClientRect();
  const mapRect = map.getBoundingClientRect();
  return {
    left: markRect.left - mapRect.left,
    top: markRect.top - mapRect.top,
    width: markRect.width,
    height: markRect.height,
    mapWidth: mapRect.width,
    mapHeight: mapRect.height,
  };
}

/** Esc clears the selection. */
function useEscapeClears(select: (id: string | null) => void) {
  useEffect(() => {
    function onKey(event: KeyboardEvent) {
      if (event.key === 'Escape') select(null);
    }
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [select]);
}

/**
 * Selection (one at a time; Esc or the empty map clears it) and hover, for the
 * map and the panels. `map` is the element the hover card is placed in.
 */
export function useSelection(map: RefObject<Element>): Selection {
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [hover, setHover] = useState<Selection['hover']>(null);
  const select = useCallback((id: string | null) => setSelectedId(id), []);
  useEscapeClears(select);
  const onHover = useCallback(
    (id: string | null, mark: Element | null) => {
      const container = map.current;
      setHover(id !== null && mark && container ? { id, anchor: anchorOf(mark, container) } : null);
    },
    [map],
  );
  return { selectedId, select, hover, onHover };
}
