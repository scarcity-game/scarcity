import { useState } from 'react';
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

function PointsSelect(props: {
  points: number;
  unspent: number;
  onChange: (points: number) => void;
}) {
  const { points, unspent, onChange } = props;
  return (
    <label>
      Spend{' '}
      <select
        aria-label="Points to spend"
        value={points}
        onChange={(event) => onChange(Number(event.target.value))}
      >
        {Array.from({ length: unspent }, (_, index) => index + 1).map((count) => (
          <option key={count} value={count}>
            {count}
          </option>
        ))}
      </select>{' '}
      of {unspent} skill points
    </label>
  );
}

function SkillRow(props: { skill: Skill; points: number; ready: boolean; onTrain: () => void }) {
  const { skill, points, ready, onTrain } = props;
  return (
    <li>
      <span className="skill-name">{skill.name}</span>
      <LevelText level={skill.level} />
      {points > 0 && (
        <>
          <span aria-hidden="true">→</span>
          <LevelText level={skill.level + points * skill.aptitude} />
          <button
            type="button"
            disabled={!ready}
            aria-label={`Train ${skill.name}`}
            onClick={onTrain}
          >
            Train
          </button>
        </>
      )}
      <span className="skill-aptitude">{formatNumber(skill.aptitude)} a point</span>
    </li>
  );
}

function SkillList(props: {
  skills: Skill[];
  points: number;
  ready: boolean;
  onTrain: (skill: string) => void;
}) {
  const { skills, onTrain, ...rest } = props;
  if (skills.length === 0) {
    return <p className="items-empty">No skills yet: each appears the first time it is used.</p>;
  }
  return (
    <ul className="items-list">
      {skills.map((skill) => (
        <SkillRow key={skill.name} skill={skill} onTrain={() => onTrain(skill.name)} {...rest} />
      ))}
    </ul>
  );
}

/** The skills the entity has discovered, and what its unspent points would make of each; the buttons post `train`. */
export function SkillsPanel({ entity, myTurn }: { entity: Resource; myTurn: boolean }) {
  const action = useActionPost(entity, myTurn);
  const [chosen, setChosen] = useState(1);
  const unspent = skillPointsOf(entity);
  const points = Math.min(chosen, unspent);
  const ready = action.ready && textList(entity, 'actions').includes('train');
  return (
    <section className="items-panel" aria-label="Skills">
      <h3>Skills</h3>
      {unspent > 0 ? (
        <PointsSelect points={points} unspent={unspent} onChange={setChosen} />
      ) : (
        <p className="items-empty">No skill points to spend: each new level gives some.</p>
      )}
      <SkillList
        skills={skillsOf(entity)}
        points={points}
        ready={ready}
        onTrain={(skill) => action.post({ type: 'train', params: { skill, points } })}
      />
      <ActionError entity={entity} error={action.error} />
    </section>
  );
}
