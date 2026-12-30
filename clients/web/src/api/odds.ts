// Odds (`docs/actions.md` "Odds"): what an action would draw, worked out by the server's own rules.
import type { Request } from '../resources/worldApi.ts';

/**
 * A split gaussian truncated at 0: about the `mode`, the likeliest value, it has the sd `left` below and `right` above.
 */
export interface DamageCurve {
  mode: number;
  left: number;
  right: number;
  mean: number;
}

/** What a weapon does on some of its hits (`docs/action-types.md`, "Procs"). */
export interface ProcOdds {
  name: string;
  /** The probability that a hit sets it off, whatever else it sets off. */
  chance: number;
  /** What it multiplies the damage of that hit by. */
  damage: number;
}

/** What a strike would draw. */
export interface Odds {
  /**
   * The hit draw, a gaussian that hits above 0, and the probability that it does. Its mean is `ln(accuracy / evasion)`:
   * the one's accuracy, and the other's evasion.
   */
  hit: {
    mean: number;
    sd: number;
    chance: number;
    accuracy: number;
    evasion: number;
    /** What the draw of a crushing hit is above, and the probability of one. */
    crushing: { above: number; chance: number };
  };
  /**
   * The hp a hit takes, after armour: the average of all hits, and the draw of a plain and of a crushing one that sets
   * off none of the `procs`. Those are empty for a striker or a weapon without any.
   */
  damage: { mean: number; plain: DamageCurve; crushing: DamageCurve; procs: ProcOdds[] };
  /** Seconds. */
  duration: number;
}

/** What a throw would draw, and whether it gets there. */
export interface ThrowOdds extends Odds {
  /** Metres, edge to edge: how far the item can be thrown, and how far the target is. */
  range: number;
  distance: number;
}

export function strikeOddsPath(striker: string, target: string): string {
  return `/api/world/odds/strike?${new URLSearchParams({ striker, target }).toString()}`;
}

export function throwOddsPath(thrower: string, target: string, item: string): string {
  return `/api/world/odds/throw?${new URLSearchParams({ thrower, target, item }).toString()}`;
}

export function getOdds<T>(request: Request, path: string, signal?: AbortSignal): Promise<T> {
  return request<T>(path, { signal });
}
