// The server's options (`docs/actions.md`, "Options") as the controls offer them: by action, with what they are aimed at.
import type { Option } from '../../api/options.ts';
import type { Resource } from '../../resources/cache.ts';

type View = ReadonlyMap<string, Resource>;

/** An option, and the resource it is aimed at. */
export interface Choice {
  option: Option;
  aim: Resource;
}

/** The options of the action `type` whose param `key` is something the view holds, nearest first. */
export function choicesOf(
  options: readonly Option[],
  type: string,
  key: string,
  view: View,
): Choice[] {
  return options
    .filter((option) => option.type === type)
    .flatMap((option) => {
      const aim = view.get(String(option.params[key]));
      return aim ? [{ option, aim }] : [];
    })
    .sort((one, other) => (one.option.distance ?? 0) - (other.option.distance ?? 0));
}

/** Those that can start from where the entity stands. */
export function startable(choices: readonly Choice[]): Choice[] {
  return choices.filter(({ option }) => option.refusal === undefined);
}

/** The one aimed at `id`, else the nearest. */
export function chosenOf(choices: readonly Choice[], id: string | null): Choice | undefined {
  return choices.find(({ aim }) => aim.id === id) ?? choices[0];
}
