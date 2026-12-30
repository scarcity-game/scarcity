import { useThreat } from './threats.ts';

/** "deadly", for a creature whose threat is known. */
export function ThreatGradeText({ id }: { id: string }) {
  const known = useThreat(id);
  if (!known) return null;
  return (
    <span className="threat" data-threat={known.threat} title="at your level">
      {known.threat}
    </span>
  );
}

/** "deadly at your level". */
export function ThreatLine({ id }: { id: string }) {
  if (!useThreat(id)) return null;
  return (
    <p className="threat-line">
      <ThreatGradeText id={id} /> at your level
    </p>
  );
}
