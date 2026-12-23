// What the action bar calls each action type (`docs/action-types.md`); an unknown type shows its name.

const LABELS: Readonly<Record<string, string>> = {
  step: 'Move',
  wait: 'Wait',
  strike: 'Strike',
  traverse: 'Take the stairs',
  train: 'Train',
  throw: 'Throw',
  dig: 'Dig',
  fill: 'Fill',
  'pick-up': 'Pick up',
  drop: 'Drop',
  equip: 'Equip',
  unequip: 'Unequip',
};

export function actionLabel(type: string): string {
  return LABELS[type] ?? type;
}
