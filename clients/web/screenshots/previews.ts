// What the mock says of a sheet with an item on or off: made up from the sheet as it is, enough to be looked at.
interface Value {
  value: number;
}

/** What is changed of a sheet. Its type in `src/` would bring the DOM's into the scripts'. */
interface Sheet {
  actions: {
    action: string;
    description: {
      facts: { fact: string; breakdown: Value }[];
      blow?: { weapon: string; accuracy: Value; damageDraw: { mean: Value } };
    };
  }[];
  defence: { evasion: Value; mitigation: { armour: Value }[] };
}

interface Change {
  unequipped: (worn: (name: string) => string) => string[];
  change: (sheet: Sheet) => void;
}

function strike(sheet: Sheet) {
  return sheet.actions.find(({ action }) => action === 'strike')!.description;
}

function armour(sheet: Sheet, factor: number) {
  for (const each of sheet.defence.mitigation) each.armour.value *= factor;
}

/** By the item's name. */
const CHANGES: Record<string, Change> = {
  greatsword: {
    unequipped: (worn) => [worn('fine short sword of cleaving (3)'), worn('buckler')],
    change(sheet) {
      const { blow, facts } = strike(sheet);
      blow!.weapon = 'greatsword';
      blow!.damageDraw.mean.value *= 1.9;
      blow!.accuracy.value *= 0.93;
      for (const each of facts) each.breakdown.value *= each.fact === 'duration' ? 1.42 : 1.35;
      sheet.defence.evasion.value *= 0.71;
    },
  },
  'plate armour': {
    unequipped: (worn) => [worn('leather armour')],
    change(sheet) {
      armour(sheet, 2.6);
      sheet.defence.evasion.value *= 0.78;
    },
  },
  buckler: {
    unequipped: (worn) => [worn('buckler')],
    change(sheet) {
      armour(sheet, 0.82);
      sheet.defence.evasion.value *= 0.77;
    },
  },
};

export function previewOf(sheet: unknown, name: string, worn: (name: string) => string): unknown {
  const after = structuredClone(sheet) as Sheet;
  const change = CHANGES[name];
  change?.change(after);
  return { ...after, unequipped: change?.unequipped(worn) ?? [] };
}
