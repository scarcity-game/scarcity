import { effectLeft, effectName, effectState } from '../../format/effectWords.ts';
import { exactNumber, exactQuantity, formatNumber, formatQuantity } from '../../format/units.ts';
import type { Resource } from '../../resources/cache.ts';
import { leftOf, numberAt, workingOn } from '../../resources/timedEffects.ts';
import { healthBand, healthOf, healthShare, type Health } from '../health.ts';
import { SpriteIcon } from '../../sprites/Sprite.tsx';
import { resourceName } from '../../resources/resourceName.ts';

interface Props {
  entity: Resource;
  myTurn: boolean;
  /** The area's game time. */
  now: number | undefined;
  /** The map is centred on this entity. */
  centred: boolean;
  onCentre: () => void;
  /** Shows the entity in the inspector. */
  onShow: (entityId: string) => void;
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

/** "7.3 / 10.5", and "+ 5.4 shell" with one. */
function healthText({ hp, maxHp }: Health, shell: number, show: (hp: number) => string): string {
  return `${show(hp)} / ${show(maxHp ?? hp)}${shell > 0 ? ` + ${show(shell)} shell` : ''}`;
}

/** The hp a shell still takes for it, along the bottom of its bar. */
function Shell({ hp, maxHp }: { hp: number; maxHp: number }) {
  if (hp === 0) return null;
  const width = `${Math.min(1, hp / maxHp) * 100}%`;
  return <div className="health-meter-shell" style={{ width }} />;
}

/**
 * The entity's health as a bar with its numbers in it, and what a shell takes before it at `now`; just the numbers
 * when it doesn't say its most.
 */
export function HealthMeter({ entity, now }: { entity: Resource; now?: number }) {
  const shell = leftOf(entity, 'absorb', now);
  const health = healthOf(entity);
  if (health === null) return null;
  const share = healthShare(health);
  if (share === null)
    return (
      <span className="health-text" title={exactNumber(health.hp)}>
        HP {formatNumber(health.hp)}
      </span>
    );
  const text = healthText(health, shell, formatNumber);
  return (
    <div
      className="health-meter"
      title={healthText(health, shell, exactNumber)}
      role="meter"
      aria-label="HP"
      aria-valuemin={0}
      aria-valuemax={health.maxHp}
      aria-valuenow={health.hp}
      aria-valuetext={text}
      data-band={healthBand(share)}
    >
      <div className="health-meter-fill" style={{ width: `${share * 100}%` }} />
      <Shell hp={shell} maxHp={health.maxHp ?? health.hp} />
      <span className="health-meter-text">HP {text}</span>
    </div>
  );
}

/** Speed, step reach and vision as they are at `now`; each only when the entity has it. */
export function unitStats(entity: Resource, now?: number): Stat[] {
  const stats: Stat[] = [];
  const lengths: [string, unknown, 'speed' | 'length'][] = [
    ['Speed', numberAt(entity, 'speed', now), 'speed'],
    ['Reach', entity.stepReach, 'length'],
    ['Vision', numberAt(entity, 'vision', now), 'length'],
  ];
  for (const [label, raw, quantity] of lengths) {
    const amount = numberOf(raw);
    if (amount !== undefined)
      stats.push({
        label,
        value: formatQuantity(amount, quantity),
        title: exactQuantity(amount, quantity),
      });
  }
  return stats;
}

/** What works on the entity, for a while or while it wears something, each with what is left of it. What it does is in the tooltip. */
function Working({ entity, now }: Pick<Props, 'entity' | 'now'>) {
  const working = workingOn(entity, now);
  if (now === undefined || working.length === 0) return null;
  return (
    <ul className="unit-effects" aria-label="Working on it">
      {working.map((effect) => (
        <li key={effect.worn ?? effect.name} title={effectState(effect, now).title}>
          {effectName(effect.name)} {effectLeft(effect, now).value}
        </li>
      ))}
    </ul>
  );
}

/** The entity's sprite, which shows it in the inspector. */
function Picture({ entity, onShow }: Pick<Props, 'entity' | 'onShow'>) {
  return (
    <button
      type="button"
      className="unit-frame-picture"
      aria-label={`Show ${resourceName(entity)} in the inspector`}
      title="Character sheet"
      onClick={() => onShow(entity.id)}
    >
      <SpriteIcon entity={entity} size={48} />
    </button>
  );
}

function Stats({ entity, now }: Pick<Props, 'entity' | 'now'>) {
  return (
    <dl className="unit-stats">
      {unitStats(entity, now).map((stat) => (
        <div key={stat.label}>
          <dt>{stat.label}</dt>
          <dd title={stat.title}>{stat.value}</dd>
        </div>
      ))}
    </dl>
  );
}

/** The entity the signed-in user controls: its sprite, name, whose turn it is and its numbers. */
export function UnitFrame({ entity, myTurn, now, centred, onCentre, onShow }: Props) {
  return (
    <section
      className="unit-frame"
      aria-label="Your entity"
      aria-keyshortcuts="ArrowLeft ArrowRight ArrowUp ArrowDown"
      data-turn={myTurn ? 'yours' : 'other'}
    >
      <Picture entity={entity} onShow={onShow} />
      <div className="unit-frame-body">
        <div className="unit-frame-title">
          <strong>{resourceName(entity)}</strong>
          <span role="status">{myTurn ? 'Your turn' : 'Not your turn'}</span>
        </div>
        <HealthMeter entity={entity} now={now} />
        <Stats entity={entity} now={now} />
        <Working entity={entity} now={now} />
      </div>
      <button type="button" aria-pressed={centred} onClick={onCentre}>
        Centre
      </button>
    </section>
  );
}
