// How each action type (`docs/action-types.md`) reads in a sentence, for the log and the entity panel.
import { field } from '../resources/fields.ts';

export interface ActionWords {
  /** "decides to ___" */
  plain: string;
  /** "goblin ___" */
  does: string;
  /** "goblin is ___" */
  doing: string;
}

function words(plain: string, does: string, doing: string): ActionWords {
  return { plain, does, doing };
}

const WORDS: Readonly<Record<string, ActionWords>> = {
  step: words('move', 'moves', 'moving'),
  wait: words('wait', 'waits', 'waiting'),
  strike: words('strike at', 'strikes at', 'striking at'),
  bash: words('bash', 'bashes', 'bashing'),
  throw: words('throw something', 'throws something', 'throwing something'),
  fly: words('fly', 'flies', 'flying'),
  traverse: words('take the stairs', 'takes the stairs', 'taking the stairs'),
  arrive: words('arrive', 'is on the way', 'arriving'),
  age: words('age', 'ages', 'ageing'),
  decay: words('decay', 'starts to decay', 'decaying'),
  'pick-up': words('pick up', 'picks up', 'picking up'),
  drop: words('drop', 'drops', 'dropping'),
  equip: words('put on', 'puts on', 'putting on'),
  unequip: words('take off', 'takes off', 'taking off'),
  train: words('train', 'trains', 'training'),
};

/** "next-stage" as "next stage". */
export function spaced(name: string): string {
  return name.replaceAll('-', ' ');
}

/** The words for an action type; one the client doesn't know reads by its name. */
export function actionWords(type: string): ActionWords {
  const name = spaced(type);
  return WORDS[type] ?? words(name, `starts to ${name}`, `busy with ${name}`);
}

/** What an action is done to: a resource's id (`target`, `item`) or a skill's name; null for neither. */
export function actionObject(params: unknown): { id: string } | { skill: string } | null {
  const id = field<unknown>(params, 'target') ?? field<unknown>(params, 'item');
  if (typeof id === 'string') return { id };
  const skill = field<unknown>(params, 'skill');
  return typeof skill === 'string' ? { skill } : null;
}
