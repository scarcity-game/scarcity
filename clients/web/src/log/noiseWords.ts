// The words for a noise heard (docs/actions.md, "Hearing"): only what `hear` says, never who made it or where.
import { field } from '../resources/fields.ts';

const SOUNDS: Readonly<Record<string, string>> = {
  step: 'footsteps',
  fight: 'fighting',
  yell: 'a yell',
};

/** "fighting"; a kind the client has no words for is "a noise". */
function soundOf(params: unknown): string {
  const voice = field<unknown>(params, 'voice');
  if (typeof voice === 'string') return `a ${voice}`;
  return SOUNDS[field<string>(params, 'kind') ?? ''] ?? 'a noise';
}

/** "howls": what one with this voice does. */
export function voices(voice: string): string {
  return /(?:s|sh|ch|x|z)$/.test(voice) ? `${voice}es` : `${voice}s`;
}

/** "fighting to the north-east"; "fighting right here" for one without a direction. */
export function heardWhat(params: unknown): string {
  const direction = field<unknown>(params, 'direction');
  const where = typeof direction === 'string' ? `to the ${direction}` : 'right here';
  return `${soundOf(params)} ${where}`;
}
