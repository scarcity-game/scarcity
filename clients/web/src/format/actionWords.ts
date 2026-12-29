// What a creature busy with each action type (`docs/action-types.md`) is doing, in words, for the entity panel.
import { field } from '../resources/fields.ts';

const DOING: Readonly<Record<string, string>> = {
  step: 'moving',
  wait: 'waiting',
  rest: 'resting',
  sleep: 'asleep',
  strike: 'striking at',
  bash: 'bashing',
  throw: 'throwing at',
  fly: 'flying',
  traverse: 'taking the stairs',
  arrive: 'arriving',
  age: 'ageing',
  decay: 'decaying',
  'pick-up': 'picking up',
  drop: 'dropping',
  equip: 'putting on',
  unequip: 'taking off',
  drink: 'drinking',
  train: 'training',
  yell: 'yelling',
};

/** "moving"; an action type the client has no words for reads by its name. */
export function doing(type: string): string {
  return DOING[type] ?? `busy with ${type.replaceAll('-', ' ')}`;
}

/** What an action is done to: a resource's id (`target`, `item`) or a skill's name; null for neither. */
export function actionObject(params: unknown): { id: string } | { skill: string } | null {
  const id = field<unknown>(params, 'target') ?? field<unknown>(params, 'item');
  if (typeof id === 'string') return { id };
  const skill = field<unknown>(params, 'skill');
  return typeof skill === 'string' ? { skill } : null;
}
