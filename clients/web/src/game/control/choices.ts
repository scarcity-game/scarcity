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

/** What lies in `stash` that can be picked up from where the entity stands: the server also lists what is too far. */
export function takeableFrom(stash: Resource, options: readonly Option[]): Option[] {
  return stash.children.flatMap((item) => {
    const option = optionOf(options, 'pick-up', { item });
    return option !== undefined && option.refusal === undefined ? [option] : [];
  });
}

/** The option of `type` with exactly these ids among its params; none when the server lists none. */
export function optionOf(
  options: readonly Option[],
  type: string,
  params: Readonly<Record<string, string | undefined>>,
): Option | undefined {
  return options.find(
    (option) =>
      option.type === type &&
      Object.entries(params).every(([key, id]) => id !== undefined && option.params[key] === id),
  );
}
