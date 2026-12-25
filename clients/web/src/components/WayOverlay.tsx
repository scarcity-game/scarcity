import type { NavigationOverlay } from '../game/control/useNavigation.ts';
import type { Resource } from '../resources/cache.ts';
import { drawnRadius } from '../sprites/choice.ts';
import { positionOf, toSvg } from './shapes.ts';

/** The creature the way goes up to. */
function AimRing({ aim }: { aim: Resource }) {
  const position = positionOf(aim);
  if (!position) return null;
  const { x, y } = toSvg(position);
  const radius = drawnRadius(aim.radius) + 0.1;
  return <circle className="way-aim" cx={x} cy={y} r={radius} vectorEffect="non-scaling-stroke" />;
}

/**
 * Navigate on the map: the way as a line round the corners to a ghost of the entity where it ends. It takes no pointer
 * events; the map's own handlers report the pointer.
 */
export function WayOverlay({ overlay }: { overlay: NavigationOverlay }) {
  const { from, legs, radius, aim } = overlay;
  const points = [from, ...legs].map((point) => toSvg(point));
  const end = legs.length > 0 ? points[points.length - 1] : undefined;
  return (
    <g className="way-overlay" pointerEvents="none">
      {aim && <AimRing aim={aim} />}
      {end && (
        <g className="way">
          <polyline
            points={points.map(({ x, y }) => `${x},${y}`).join(' ')}
            vectorEffect="non-scaling-stroke"
          />
          <circle
            cx={end.x}
            cy={end.y}
            r={Math.max(radius, 0.1)}
            vectorEffect="non-scaling-stroke"
          />
        </g>
      )}
    </g>
  );
}
