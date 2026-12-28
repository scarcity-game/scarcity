import { coloursStyle } from './colours.ts';
import { manifest, type Worn } from './manifest.ts';

const BOX = { x: -16, y: -16, width: 32, height: 32 };

/** An asterisk at the corner: there is more than what is drawn. */
const ASTERISK = 'M 11 -15 L 11 -7 M 7.5 -13 L 14.5 -9 M 7.5 -9 L 14.5 -13';

function MoreMark() {
  return (
    <g className="sprite-more" fill="none" strokeLinecap="round">
      <path d={ASTERISK} stroke="#231d17" strokeWidth={5} />
      <path d={ASTERISK} stroke="#ffd75e" strokeWidth={2.2} />
    </g>
  );
}

/**
 * An item lying by itself, on the sprite grid: its picture in its own colours, with the mark of its quality, and
 * an asterisk when it lies with `more`. Nothing when its look has no picture.
 */
export function ItemPicture({ item, more = false }: { item: Worn; more?: boolean }) {
  const picture = manifest.items[item.overlay];
  if (picture === undefined) return null;
  const quality = item.quality === undefined ? undefined : manifest.qualities[item.quality];
  return (
    <>
      <g className="sprite-item" style={coloursStyle(item.colours)}>
        <use href={`#${picture.symbol}`} {...BOX} />
      </g>
      {quality !== undefined && (
        <g
          className="sprite-quality"
          transform={`translate(${picture.mark[0]} ${picture.mark[1]}) scale(1.6)`}
          style={coloursStyle(quality.colours)}
        >
          <use href={`#${quality.symbol}`} {...BOX} />
        </g>
      )}
      {more && <MoreMark />}
    </>
  );
}

/** The item's picture for the inspector, `size` px square. */
export function ItemIcon({ size = 40, ...look }: { item: Worn; more?: boolean; size?: number }) {
  return (
    <svg
      className="sprite-icon"
      viewBox="-16 -16 32 32"
      width={size}
      height={size}
      aria-hidden="true"
      data-icon="item"
    >
      <ItemPicture {...look} />
    </svg>
  );
}
