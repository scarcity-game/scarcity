// Threats (`docs/actions.md` "Odds"): how a fight with each creature in sight would go, by the server's own rules.

/** From the least dangerous. */
export const THREAT_GRADES = ['easy', 'fair', 'hard', 'deadly'] as const;
export type ThreatGrade = (typeof THREAT_GRADES)[number];

export interface Threat {
  /** The creature. */
  entity: string;
  threat: ThreatGrade;
  /** Seconds the user's entity should live against it; absent when it can't be hurt by it. */
  lasts?: number;
  /** Seconds the creature should live against the user's entity. */
  foeLasts: number;
}

export interface ThreatsAnswer {
  time: number;
  threats: Threat[];
}

export function threatsPath(entity: string): string {
  return `/api/world/odds/threats?${new URLSearchParams({ entity }).toString()}`;
}
