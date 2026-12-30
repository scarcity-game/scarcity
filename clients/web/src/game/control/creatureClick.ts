// What a right click on a creature does: the user's choice, among the action settings.

/** Strike it or throw at it, going up to it first when it is too far; or only go up to it, so many metres edge to edge. */
export type CreatureClick = 'strike' | 'throw' | 1 | 2 | 3 | 5 | 8;

export const STOP_DISTANCES = [1, 2, 3, 5, 8] as const satisfies readonly CreatureClick[];
