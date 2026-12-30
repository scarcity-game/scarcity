import type { ReactNode } from 'react';

interface AreaScreenProps {
  /** What the user does: their entity, its actions, the log. */
  left: ReactNode;
  map: ReactNode;
  /** What the user looks at. */
  right: ReactNode;
}

/**
 * The area as an application screen: a square map between two columns, each of which scrolls inside itself. The map's
 * size follows from the window alone, so nothing in the columns moves or resizes it (`docs/live-area.md`, "Area screen").
 */
export function AreaScreen({ left, map, right }: AreaScreenProps) {
  return (
    <div className="area-screen">
      <div className="area-column">{left}</div>
      <div className="area-map">{map}</div>
      <div className="area-column">{right}</div>
    </div>
  );
}
