import { createContext, useContext } from 'react';
import type { WindowSpec } from './useWindows.ts';

/** Opens a window of the area page, or brings it to the front. Outside of one it does nothing. */
export const ShowWindow = createContext<(spec: WindowSpec) => void>(() => {});

export function useShowWindow(): (spec: WindowSpec) => void {
  return useContext(ShowWindow);
}
