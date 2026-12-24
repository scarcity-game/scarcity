import type { Resource } from '../resources/cache.ts';

export interface Health {
  hp: number;
  /** The most it has when whole; absent when the entity doesn't say. */
  maxHp: number | undefined;
}

function finite(value: unknown): number | undefined {
  return typeof value === 'number' && Number.isFinite(value) ? value : undefined;
}

/** The hp of a damageable entity (`docs/resources.md`); null for one that has none. */
export function healthOf(entity: Resource): Health | null {
  const hp = finite(entity.hp);
  if (entity.damageable !== true || hp === undefined) return null;
  return { hp, maxHp: finite(entity.maxHp) };
}

/** How whole it is, 0 to 1; null when its most isn't known. */
export function healthShare({ hp, maxHp }: Health): number | null {
  return maxHp !== undefined && maxHp > 0 ? Math.min(1, Math.max(0, hp / maxHp)) : null;
}

export type HealthBand = 'high' | 'middle' | 'low';

/** The colour of a health bar: over half, over a quarter, or less. */
export function healthBand(share: number): HealthBand {
  if (share > 0.5) return 'high';
  return share > 0.25 ? 'middle' : 'low';
}
