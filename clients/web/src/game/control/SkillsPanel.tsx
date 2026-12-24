import { exactNumber, formatNumber } from '../../format/units.ts';
import type { Resource } from '../../resources/cache.ts';
import { ActionError } from './ActionError.tsx';
import { textList } from './itemRules.ts';
import { skillFactor, skillPointsOf, skillsOf, type Skill } from './skillRules.ts';
import { useActionPost } from './useActionPost.ts';

/** "3 (×1.288)": a skill's level and what it multiplies. */
function LevelText({ level }: { level: number }) {
  return (
    <span title={`level ${exactNumber(level)}, factor ${exactNumber(skillFactor(level))}`}>
      {formatNumber(level)} (×{formatNumber(skillFactor(level))})
    </span>
  );
}

interface Training {
  /** There is a point to spend. */
  offered: boolean;
  /** It can be spent now. */
  ready: boolean;
  /** Spends one point on `skill`. */
  train: (skill: string) => void;
}

/** A skill as it is and, with a point to spend, the button that spends it and what the skill becomes. */
function SkillRow({ skill, training }: { skill: Skill; training: Training }) {
  const { name, level, aptitude } = skill;
  return (
    <li>
      <span className="skill-name">{name}</span>
      <LevelText level={level} />
      {training.offered && (
        <>
          <button
            type="button"
            disabled={!training.ready}
            aria-label={`Train ${name}`}
            onClick={() => training.train(name)}
          >
            +
          </button>
          <span aria-hidden="true">→</span>
          <LevelText level={level + aptitude} />
        </>
      )}
    </li>
  );
}

function PointsText({ unspent }: { unspent: number }) {
  if (unspent === 0) {
    return <p className="items-empty">No skill points to spend: each new level gives some.</p>;
  }
  return <p className="skill-points">Points to spend: {unspent}, no refunds.</p>;
}

/** The skills the entity has discovered; while it has points to spend, a "+" by each spends one on it (`train`). */
export function SkillsPanel({ entity, myTurn }: { entity: Resource; myTurn: boolean }) {
  const action = useActionPost(entity, myTurn);
  const skills = skillsOf(entity);
  const unspent = skillPointsOf(entity);
  const training: Training = {
    offered: unspent > 0,
    ready: action.ready && textList(entity, 'actions').includes('train'),
    train: (skill) => action.post({ type: 'train', params: { skill, points: 1 } }),
  };
  return (
    <section className="items-panel skills-panel" aria-label="Skills">
      <h3>Skills</h3>
      <PointsText unspent={unspent} />
      {skills.length === 0 && (
        <p className="items-empty">No skills yet: each appears the first time it is used.</p>
      )}
      <ul className="items-list">
        {skills.map((skill) => (
          <SkillRow key={skill.name} skill={skill} training={training} />
        ))}
      </ul>
      <ActionError entity={entity} error={action.error} />
    </section>
  );
}
