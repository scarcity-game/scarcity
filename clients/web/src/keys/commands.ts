/** What a key does on the area page. A new command is one entry, and a `useCommandKey` where it is done. */
export const COMMANDS = [
  { id: 'strike', label: 'Strike', group: 'Actions', key: 's' },
  { id: 'throw', label: 'Throw', group: 'Actions', key: 't' },
  { id: 'bash', label: 'Bash', group: 'Actions', key: 'b' },
  { id: 'go', label: 'Go to', group: 'Actions', key: 'g' },
  { id: 'rest', label: 'Rest', group: 'Actions', key: 'r' },
  { id: 'rest-to-full', label: 'Rest to full', group: 'Actions', key: 'f' },
  { id: 'drink', label: 'Drink', group: 'Actions', key: 'd' },
  { id: 'pick-up', label: 'Pick up', group: 'Actions', key: 'p' },
  { id: 'stairs', label: 'Take stairs', group: 'Actions', key: '>' },
  { id: 'yell', label: 'Yell', group: 'Actions', key: 'y' },
  { id: 'collect', label: 'Collect', group: 'Actions', key: 'o' },
  { id: 'character', label: 'Character', group: 'View', key: '1' },
  { id: 'inventory', label: 'Inventory', group: 'View', key: '2' },
  { id: 'equipment', label: 'Equipment', group: 'View', key: '3' },
  { id: 'skills', label: 'Skills', group: 'View', key: '4' },
  { id: 'nearby', label: 'Nearby', group: 'View', key: '5' },
  { id: 'log', label: 'Log', group: 'View', key: '6' },
  { id: 'chat', label: 'Chat', group: 'View', key: '7' },
  { id: 'next-target', label: 'Next foe', group: 'View', key: 'Tab' },
  { id: 'centre', label: 'Centre', group: 'View', key: 'c' },
  { id: 'zoom-in', label: 'Zoom in', group: 'Map', key: '+' },
  { id: 'zoom-out', label: 'Zoom out', group: 'Map', key: '-' },
  { id: 'fit', label: 'Fit', group: 'Map', key: '0' },
] as const;

export type Command = (typeof COMMANDS)[number]['id'];

/** Those whose button has settings of its own. */
const CONFIGURED = [
  'throw',
  'go',
  'rest',
  'drink',
  'collect',
] as const satisfies readonly Command[];
export type ConfiguredCommand = (typeof CONFIGURED)[number];

export function isConfigured(command: Command): command is ConfiguredCommand {
  return CONFIGURED.some((each) => each === command);
}

export const COMMAND_GROUPS = ['Actions', 'View', 'Map'] as const;

export function labelOf(command: Command): string {
  return COMMANDS.find(({ id }) => id === command)!.label;
}
