// Threats (`docs/actions.md` "Odds"): how dangerous each creature in sight is, by the server's own rules.

/** From the least dangerous. */
export const THREAT_GRADES = ['easy', 'fair', 'hard', 'deadly'] as const;
export type ThreatGrade = (typeof THREAT_GRADES)[number];

export interface Threat {
  /** The creature. */
  entity: string;
  threat: ThreatGrade;
}

export interface ThreatsAnswer {
  time: number;
  threats: Threat[];
}

export function threatsPath(entity: string): string {
  return `/api/world/odds/threats?${new URLSearchParams({ entity }).toString()}`;
}
