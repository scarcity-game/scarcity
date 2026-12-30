import type { ReactNode } from 'react';
import { exactNumber, formatNumber } from '../format/units.ts';
import type { Shown } from './facts.ts';

export function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="sheet-section" aria-label={title}>
      <h4>{title}</h4>
      {children}
    </section>
  );
}

/** A line of a sheet: what it is, and its number. */
export function Row({ label, children }: { label: ReactNode; children: ReactNode }) {
  return (
    <p className="sheet-row">
      <span>{label}</span>
      <span>{children}</span>
    </p>
  );
}

export function ShownText({ shown }: { shown: Shown }) {
  return <span title={shown.title}>{shown.value}</span>;
}

export function percentOf(share: number): Shown {
  return { value: `${formatNumber(share * 100)}%`, title: exactNumber(share) };
}

/** `shown`, the text of `value`, with a "+" unless it is below 0. */
export function signed(value: number, shown: Shown): Shown {
  return value < 0 ? shown : { value: `+${shown.value}`, title: shown.title && `+${shown.title}` };
}

export function signedPercent(share: number): Shown {
  return signed(share, percentOf(share));
}
