/** Brings what opened below the edge of the list into sight; for a `ref`. */
export function intoSight(element: HTMLElement | null): void {
  element?.scrollIntoView?.({ block: 'nearest' });
}
