import type { ReactNode } from 'react';

/** The heights the controls of the user's own entity last took, to keep their room while it is on the stairs. */
export interface Heights {
  controls: number;
  views: number;
}

interface HeldPlaceProps {
  heights: Heights;
  part: keyof Heights;
  /** Keep the room though there is nothing to show. */
  holding: boolean;
  children: ReactNode;
}

/** Its children, or while `holding` the room they took last, so that nothing below them moves. */
export function HeldPlace({ heights, part, holding, children }: HeldPlaceProps) {
  if (!children) {
    return holding ? <div className="held-place" style={{ height: heights[part] }} /> : null;
  }
  return (
    <div
      className="held-place"
      ref={(node) => {
        if (node) heights[part] = node.offsetHeight;
      }}
    >
      {children}
    </div>
  );
}
