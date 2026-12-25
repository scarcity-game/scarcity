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

export function percentOf(share: number): Shown {
  return { value: `${formatNumber(share * 100)}%`, title: exactNumber(share) };
}
