import type { CSSProperties } from 'react';
import type { Colours } from './manifest.ts';

/** Colours as the CSS variables the sheets paint their slots with: `--sprite-<slot>`. */
export function coloursStyle(colours: Colours): CSSProperties {
  return Object.fromEntries(
    Object.entries(colours).map(([slot, colour]) => [`--sprite-${slot}`, colour]),
  ) as CSSProperties;
}
