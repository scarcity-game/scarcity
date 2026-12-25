import { exactNumber, exactQuantity, formatNumber, formatQuantity } from '../../format/units.ts';
import type { Resource } from '../../resources/cache.ts';
import { healthBand, healthOf, healthShare } from '../health.ts';
import { SpriteIcon } from '../../sprites/Sprite.tsx';
import { resourceName } from '../../views/GamesView.tsx';

interface Props {
  entity: Resource;
  myTurn: boolean;
  /** The map is centred on this entity. */
  centred: boolean;
  onCentre: () => void;
}

interface Stat {
  label: string;
  value: string;
  /** The exact value. */
  title: string;
}

function numberOf(value: unknown): number | undefined {
  return typeof value === 'number' && Number.isFinite(value) ? value : undefined;
}

/** The entity's health as a bar with its numbers in it; just the numbers when it doesn't say its most. */
export function HealthMeter({ entity }: { entity: Resource }) {
  const health = healthOf(entity);
  if (health === null) return null;
  const share = healthShare(health);
  if (share === null)
    return (
      <span className="health-text" title={exactNumber(health.hp)}>
        HP {formatNumber(health.hp)}
      </span>
    );
  const most = health.maxHp ?? health.hp;
  const text = `${formatNumber(health.hp)} / ${formatNumber(most)}`;
  return (
    <div
      className="health-meter"
      title={`${exactNumber(health.hp)} / ${exactNumber(most)}`}
      role="meter"
      aria-label="HP"
      aria-valuemin={0}
      aria-valuemax={health.maxHp}
      aria-valuenow={health.hp}
      aria-valuetext={text}
      data-band={healthBand(share)}
    >
      <div className="health-meter-fill" style={{ width: `${share * 100}%` }} />
      <span className="health-meter-text">HP {text}</span>
    </div>
  );
}

/** Speed, step reach and vision; each only when the entity has it. */
export function unitStats(entity: Resource): Stat[] {
  const stats: Stat[] = [];
  const lengths: [string, unknown, 'speed' | 'length'][] = [
    ['Speed', entity.speed, 'speed'],
    ['Reach', entity.stepReach, 'length'],
    ['Vision', entity.vision, 'length'],
  ];
  for (const [label, raw, quantity] of lengths) {
    const n = numberOf(raw);
    if (n !== undefined)
      stats.push({ label, value: formatQuantity(n, quantity), title: exactQuantity(n, quantity) });
  }
  return stats;
}

/** The entity the signed-in user controls: its sprite, name, whose turn it is and its numbers. */
export function UnitFrame({ entity, myTurn, centred, onCentre }: Props) {
  return (
    <section
      className="unit-frame"
      aria-label="Your entity"
      aria-keyshortcuts="ArrowLeft ArrowRight ArrowUp ArrowDown"
      data-turn={myTurn ? 'yours' : 'other'}
    >
      <SpriteIcon entity={entity} size={48} />
      <div className="unit-frame-body">
        <div className="unit-frame-title">
          <strong>{resourceName(entity)}</strong>
          <span role="status">{myTurn ? 'Your turn' : 'Not your turn'}</span>
        </div>
        <HealthMeter entity={entity} />
        <dl className="unit-stats">
          {unitStats(entity).map((s) => (
            <div key={s.label}>
              <dt>{s.label}</dt>
              <dd title={s.title}>{s.value}</dd>
            </div>
          ))}
        </dl>
      </div>
      <button type="button" aria-pressed={centred} onClick={onCentre}>
        Centre
      </button>
    </section>
  );
}
