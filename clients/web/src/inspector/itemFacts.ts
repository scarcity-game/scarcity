// The rows of an item's panel (`docs/items.md`): only what the item carries, what it is for first.
import { draughtWords, enchantmentWords, procWords } from '../format/effectWords.ts';
import {
  exactNumber,
  exactQuantity,
  formatNumber,
  formatQuantity,
  type Quantity,
} from '../format/units.ts';
import { slotLabel, textList } from '../game/control/itemRules.ts';
import type { Resource } from '../resources/cache.ts';
import { field, finiteNumber, numberField } from '../resources/fields.ts';
import type { Fact } from './facts.ts';

const DAMAGE_TYPES = ['slashing', 'piercing', 'bludgeoning'] as const;

function percent(share: number): string {
  return `${formatNumber(share * 100)}%`;
}

/** A row for a number the item carries; none without one. */
function numberRow(
  label: string,
  value: unknown,
  shown: (value: number) => string,
  exact: (value: number) => string = exactNumber,
): Fact[] {
  const parsed = finiteNumber(value);
  return parsed === undefined ? [] : [{ label, value: shown(parsed), title: exact(parsed) }];
}

function quantityRow(label: string, value: unknown, quantity: Quantity): Fact[] {
  return numberRow(
    label,
    value,
    (parsed) => formatQuantity(parsed, quantity),
    (parsed) => exactQuantity(parsed, quantity),
  );
}

function textRow(label: string, value: unknown): Fact[] {
  return typeof value === 'string' && value !== '' ? [{ label, value }] : [];
}

/** A number for each damage type, each written by `shown`, with the exact ones on hover. */
function typesRow(label: string, types: unknown, shown: (value: number) => string): Fact[] {
  const given = DAMAGE_TYPES.flatMap((type) => {
    const value = numberField(types, type);
    return value === undefined ? [] : [{ type, value }];
  });
  if (given.length === 0) return [];
  return [
    {
      label,
      value: given.map(({ type, value }) => `${shown(value)} ${type}`).join(', '),
      title: given.map(({ type, value }) => `${exactNumber(value)} ${type}`).join(', '),
    },
  ];
}

/** Without the types that are no part of the damage. */
function splitRow(types: unknown): Fact[] {
  const dealt = DAMAGE_TYPES.filter((type) => numberField(types, type) !== 0);
  const split = Object.fromEntries(dealt.map((type) => [type, numberField(types, type)]));
  return typesRow('damage split', split, percent);
}

/** How what the wielder's attributes add splits; a weapon without `finesse` has 0 of it. */
function finesseRow(weapon: unknown): Fact {
  const finesse = numberField(weapon, 'finesse') ?? 0;
  const parts = [
    finesse > 0 ? `${percent(finesse)} dexterity` : '',
    finesse < 1 ? `${percent(1 - finesse)} strength` : '',
  ];
  return {
    label: 'attributes',
    value: parts.filter((part) => part !== '').join(', '),
    title: `finesse ${exactNumber(finesse)}`,
  };
}

function weaponRows(item: Resource): Fact[] {
  const weapon = field<unknown>(item, 'weapon');
  if (weapon === undefined) return [];
  const procs = procWords(item);
  return [
    ...quantityRow('damage', field(weapon, 'damage'), 'hp'),
    ...splitRow(field(weapon, 'damageTypes')),
    ...numberRow('accuracy', field(weapon, 'accuracy'), (value) => `×${formatNumber(value)}`),
    ...quantityRow('reach', field(weapon, 'reach'), 'length'),
    ...quantityRow('strike time', field(weapon, 'strikeTime'), 'time'),
    ...textRow('skill', field(weapon, 'skill')),
    finesseRow(weapon),
    ...(procs ? [{ label: 'strikes', ...procs }] : []),
  ];
}

function armourRows(item: Resource): Fact[] {
  const armour = field<unknown>(item, 'armour');
  return [
    ...typesRow('protection', field(armour, 'protection'), formatNumber),
    ...numberRow('covers', field(armour, 'coverage'), (value) => `${percent(value)} of the body`),
    // The factor grows with the holder's skill (`docs/items.md`, "Armour").
    ...numberRow(
      'evasion',
      field(field<unknown>(item, 'shield'), 'evasion'),
      (value) => `+${percent(value)}, more with the shields skill`,
    ),
  ];
}

/** Where it goes, all slots at once, and whether it is there now. */
function wearingRows(item: Resource): Fact[] {
  const slots = textList(item, 'slots').map((slot) => slotLabel(slot));
  return [
    ...(slots.length > 0 ? [{ label: 'slots', value: slots.join(' and ') }] : []),
    ...(item.equipped === true ? [{ label: 'equipped', value: 'yes' }] : []),
  ];
}

/** What drinking, striking with or wearing it does, what it is, its mass last. */
export function itemFacts(item: Resource): Fact[] {
  const draught = draughtWords(item);
  const enchantment = enchantmentWords(item);
  return [
    ...(draught ? [{ label: 'drunk', ...draught }] : []),
    ...weaponRows(item),
    ...(item.throwable === true ? [{ label: 'thrown', value: 'can be thrown' }] : []),
    ...armourRows(item),
    ...(enchantment ? [{ label: 'enchantment', ...enchantment }] : []),
    ...textRow('quality', item.quality),
    ...wearingRows(item),
    ...numberRow('count', item.count, formatNumber),
    ...quantityRow('mass', item.mass, 'mass'),
  ];
}
