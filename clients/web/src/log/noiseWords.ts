// The words for a noise heard (docs/actions.md, "Hearing"): only what `hear` says, never who made it or where.
import { field } from '../resources/fields.ts';

const SOUNDS: Readonly<Record<string, string>> = {
  step: 'footsteps',
  fight: 'fighting',
  yell: 'a yell',
};

/** "fighting"; a kind the client has no words for is "a noise". */
function soundOf(params: unknown): string {
  return SOUNDS[field<string>(params, 'kind') ?? ''] ?? 'a noise';
}

/** "fighting to the north-east"; "fighting right here" for one without a direction. */
export function heardWhat(params: unknown): string {
  const direction = field<unknown>(params, 'direction');
  const where = typeof direction === 'string' ? `to the ${direction}` : 'right here';
  return `${soundOf(params)} ${where}`;
}
