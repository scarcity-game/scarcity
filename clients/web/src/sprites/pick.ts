// Small pure helpers shared by the sprite rules: colour mixing, and a stable number from an id.

/** `hex` (#rrggbb) mixed toward `toward` by `amount` (0..1); content/sprites mixes the same way (`scripts/lib.mjs`). */
export function mix(hex: string, toward: string, amount: number): string {
  function ch(colour: string, i: number): number {
    return parseInt(colour.slice(i, i + 2), 16);
  }
  return `#${[1, 3, 5]
    .map((i) =>
      Math.round(ch(hex, i) + (ch(toward, i) - ch(hex, i)) * amount)
        .toString(16)
        .padStart(2, '0'),
    )
    .join('')}`;
}

/** A stable offset in `[0, spanMs)` from an id, so entities of one category do not step in unison. */
export function phaseOf(id: string, spanMs: number): number {
  let hash = 0;
  for (const ch of id) hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
  return hash % Math.max(1, spanMs);
}
