// How far from a creature a walk up to it ends: the user's choice, in the Navigate control.

/** `strike`, `throw`, or metres, edge to edge. */
export type StopAt = 'strike' | 'throw' | 1 | 2 | 3 | 5 | 8;

export const STOP_DISTANCES = [1, 2, 3, 5, 8] as const satisfies readonly StopAt[];
