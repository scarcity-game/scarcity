import type { Threat } from '../api/threats.ts';
import { exactQuantity, formatRoughQuantity } from '../format/units.ts';
import { useThreat } from './threats.ts';

/** "you last 14 s, it 12 s" or "it can't hurt you and lasts 12 s": the numbers behind a threat. */
function numbers({ lasts, foeLasts }: Threat, show: (seconds: number, unit: 'time') => string) {
  const you =
    lasts === undefined ? "it can't hurt you and lasts" : `you last ${show(lasts, 'time')}, it`;
  return `${you} ${show(foeLasts, 'time')}`;
}

/** "deadly", for a creature whose threat is known. */
export function ThreatGradeText({ id }: { id: string }) {
  const known = useThreat(id);
  if (!known) return null;
  return (
    <span className="threat" data-threat={known.threat} title={numbers(known, exactQuantity)}>
      {known.threat}
    </span>
  );
}

/** "deadly: you last 14 s, it 40 s", blow for blow, as both are now. */
export function ThreatLine({ id }: { id: string }) {
  const known = useThreat(id);
  if (!known) return null;
  return (
    <p className="threat-line">
      <ThreatGradeText id={id} />
      {': '}
      <span title={numbers(known, exactQuantity)}>{numbers(known, formatRoughQuantity)}</span>
    </p>
  );
}
