// What the Skills panel reads off an entity (`docs/creatures.md`, "Skills"). The server decides what a training does;
// these are its published rules, so the panel can show it beforehand.
import type { Resource } from '../../resources/cache.ts';
import { field } from '../../resources/fields.ts';

/** The skill level at which a skill's factor is 1 + ln 2. */
const SKILL_K = 9;

export interface Skill {
  name: string;
  level: number;
  /** The levels one point buys. */
  aptitude: number;
}

/** The skills the entity has discovered, in the order it found them. */
export function skillsOf(entity: Resource): Skill[] {
  const skills = entity.skills;
  if (typeof skills !== 'object' || skills === null) return [];
  return Object.entries(skills)
    .filter((entry): entry is [string, number] => typeof entry[1] === 'number')
    .map(([name, level]) => ({
      name,
      level,
      aptitude: field<number>(entity.aptitudes, name) ?? 1,
    }));
}

/** The entity's unspent skill points. */
export function skillPointsOf(entity: Resource): number {
  return typeof entity.skillPoints === 'number' ? entity.skillPoints : 0;
}

/** What a skill at `level` multiplies: 1 at 0, with no cap. */
export function skillFactor(level: number): number {
  return 1 + Math.log(1 + level / SKILL_K);
}
