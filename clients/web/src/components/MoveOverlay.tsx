import type { MoveOverlay as Overlay } from '../game/control/useMoveMode.ts';
import type { Resource } from '../resources/cache.ts';
import { drawnRadius } from '../sprites/choice.ts';
import { positionOf, toSvg } from './shapes.ts';

/** The creature the step goes up to. */
function AimRing({ aim }: { aim: Resource }) {
  const position = positionOf(aim);
  if (!position) return null;
  const { x, y } = toSvg(position);
  const radius = drawnRadius(aim.radius) + 0.1;
  return <circle className="move-aim" cx={x} cy={y} r={radius} vectorEffect="non-scaling-stroke" />;
}

/**
 * Move mode on the map: the entity's step reach as a circle, and the step under the pointer as a
 * line to a ghost of the entity where it would go (at the reach's edge when pulled back). It takes
 * no pointer events; the map's own handlers report the pointer.
 */
export function MoveOverlay({ overlay }: { overlay: Overlay }) {
  const from = toSvg(overlay.from);
  const { reach, preview, radius, aim } = overlay;
  const to = preview && toSvg(preview.to);
  return (
    <g className="move-overlay" pointerEvents="none">
      {reach !== undefined && (
        <circle
          className="move-reach"
          cx={from.x}
          cy={from.y}
          r={reach}
          vectorEffect="non-scaling-stroke"
        />
      )}
      {aim && <AimRing aim={aim} />}
      {to && (
        <g className="move-preview" data-pulled-back={preview.pulledBack ? 'true' : undefined}>
          <line x1={from.x} y1={from.y} x2={to.x} y2={to.y} vectorEffect="non-scaling-stroke" />
          <circle cx={to.x} cy={to.y} r={Math.max(radius, 0.1)} vectorEffect="non-scaling-stroke" />
        </g>
      )}
    </g>
  );
}
