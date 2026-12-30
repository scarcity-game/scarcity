import { createContext, useContext, type ReactNode } from 'react';
import type { CreatureSheet } from '../api/sheet.ts';
import { useShowWindow } from '../windows/ShowWindow.ts';
import { isGiven, numberOf } from './sheetNumbers.ts';

/** Whose sheet the links within are to. */
export const SheetOf = createContext<{ id: string; sheet: CreatureSheet } | null>(null);

export function LinkButton({ onOpen, children }: { onOpen: () => void; children: ReactNode }) {
  return (
    <button type="button" className="sheet-link" onClick={onOpen}>
      {children}
    </button>
  );
}

interface SheetLinkProps {
  part: string;
  /** Opens the curve behind its share, not the part. */
  source?: string;
  children: ReactNode;
}

function opens(sheet: CreatureSheet, part: string): boolean {
  if (part.startsWith('stat:') || part.startsWith('action:')) return true;
  const number = numberOf(sheet, part);
  return number !== undefined && !isGiven(number.breakdown);
}

/** Opens the window of a part of the sheet; only its text when there is no more to say of it. */
export function SheetLink({ part, source, children }: SheetLinkProps) {
  const show = useShowWindow();
  const of = useContext(SheetOf);
  if (!of || !opens(of.sheet, part)) return children;
  return (
    <LinkButton onOpen={() => show({ kind: 'part', id: of.id, part, source })}>
      {children}
    </LinkButton>
  );
}
