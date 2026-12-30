import type { CSSProperties } from 'react';
import { type Preference, readPreference, usePreference } from './store.ts';

/** A message's category: one tab of the Messages panel (epic #261). */
export type MessageCategory = 'game' | 'client' | 'server' | 'ooc';

export const MESSAGE_CATEGORIES: { id: MessageCategory; label: string }[] = [
  { id: 'game', label: 'Game' },
  { id: 'client', label: 'Client' },
  { id: 'server', label: 'Server' },
  { id: 'ooc', label: 'OOC' },
];

export const MIN_LEVEL = 0;
export const MAX_LEVEL = 11;
/** Messages under this level are hidden unless the player chooses another minimum. */
export const DEFAULT_MIN_LEVEL = 5;

export interface MessageColours {
  /** `#rrggbb` */
  fg: string;
  bg: string;
}

/** The page is light or dark as the browser or the system says. */
export const COLOUR_MODES = ['light', 'dark'] as const;
export type ColourMode = (typeof COLOUR_MODES)[number];
export type ModeColours = Readonly<Record<ColourMode, MessageColours>>;

export interface MessageType {
  id: string;
  label: string;
  category: MessageCategory;
  defaults: ModeColours;
}

function pair(fg: string, bg: string): MessageColours {
  return { fg, bg };
}

/** What a type the catalogue doesn't know looks like, by category. */
export const CATEGORY_COLOURS: Record<MessageCategory, ModeColours> = {
  game: { light: pair('#374151', '#f3f4f6'), dark: pair('#d1d5db', '#23262b') },
  client: { light: pair('#7f1d1d', '#fee2e2'), dark: pair('#fecaca', '#4a1515') },
  server: { light: pair('#713f12', '#fef9c3'), dark: pair('#fef08a', '#3a2c0a') },
  ooc: { light: pair('#1f2937', '#e0f2fe'), dark: pair('#e0f2fe', '#12303f') },
};

/**
 * Every message type the client knows. A new type is one entry; the page lists it under its
 * category. Routine types are muted, errors and deaths stand out, in both modes; every default has a contrast
 * of at least 4.5:1 (`messages.test.ts`).
 */
export const MESSAGE_TYPES: MessageType[] = [
  {
    id: 'movement',
    label: 'Movement',
    category: 'game',
    defaults: { light: pair('#4b5563', '#f3f4f6'), dark: pair('#a3abb8', '#1f2226') },
  },
  {
    id: 'intent',
    label: 'Intent',
    category: 'game',
    defaults: { light: pair('#1e3a8a', '#dbeafe'), dark: pair('#bfdbfe', '#172a54') },
  },
  {
    id: 'attack',
    label: 'Attack',
    category: 'game',
    defaults: { light: pair('#7c2d12', '#ffedd5'), dark: pair('#fed7aa', '#3b1d0f') },
  },
  {
    id: 'damage',
    label: 'Damage',
    category: 'game',
    defaults: { light: pair('#7c2d12', '#fdba74'), dark: pair('#ffedd5', '#7c2d12') },
  },
  {
    id: 'death',
    label: 'Death',
    category: 'game',
    defaults: { light: pair('#ffffff', '#991b1b'), dark: pair('#ffffff', '#991b1b') },
  },
  {
    id: 'experience',
    label: 'Experience',
    category: 'game',
    defaults: { light: pair('#3f6212', '#ecfccb'), dark: pair('#d9f99d', '#243510') },
  },
  {
    id: 'level_up',
    label: 'Level up',
    category: 'game',
    defaults: { light: pair('#ffffff', '#166534'), dark: pair('#ffffff', '#166534') },
  },
  {
    id: 'skill',
    label: 'Skill',
    category: 'game',
    defaults: { light: pair('#581c87', '#f3e8ff'), dark: pair('#e9d5ff', '#321650') },
  },
  {
    id: 'item',
    label: 'Item',
    category: 'game',
    defaults: { light: pair('#134e4a', '#ccfbf1'), dark: pair('#99f6e4', '#0f3532') },
  },
  {
    id: 'noise',
    label: 'Noise',
    category: 'game',
    defaults: { light: pair('#164e63', '#cffafe'), dark: pair('#a5f3fc', '#11343f') },
  },
  {
    id: 'wait',
    label: 'Wait',
    category: 'game',
    defaults: { light: pair('#4b5563', '#f9fafb'), dark: pair('#a3abb8', '#1b1d20') },
  },
  {
    id: 'event',
    label: 'Event',
    category: 'game',
    defaults: { light: pair('#374151', '#f3f4f6'), dark: pair('#d1d5db', '#23262b') },
  },
  {
    id: 'turn',
    label: 'Turn',
    category: 'game',
    defaults: { light: pair('#4b5563', '#e5e7eb'), dark: pair('#a3abb8', '#2a2e34') },
  },
  {
    id: 'snapshot',
    label: 'Snapshot',
    category: 'game',
    defaults: { light: pair('#4b5563', '#e5e7eb'), dark: pair('#a3abb8', '#2a2e34') },
  },
  {
    id: 'rest-error',
    label: 'Request failed',
    category: 'client',
    defaults: { light: pair('#ffffff', '#b91c1c'), dark: pair('#ffffff', '#b91c1c') },
  },
  {
    id: 'ws-error',
    label: 'Connection lost',
    category: 'client',
    defaults: { light: pair('#ffffff', '#7f1d1d'), dark: pair('#ffffff', '#7f1d1d') },
  },
  {
    id: 'connection',
    label: 'Connection',
    category: 'client',
    defaults: { light: pair('#14532d', '#dcfce7'), dark: pair('#bbf7d0', '#12351f') },
  },
  {
    id: 'system',
    label: 'System',
    category: 'server',
    defaults: { light: pair('#713f12', '#fef08a'), dark: pair('#fef08a', '#3d2f0a') },
  },
  {
    id: 'chat',
    label: 'Chat',
    category: 'ooc',
    defaults: { light: pair('#1f2937', '#e0f2fe'), dark: pair('#e0f2fe', '#12303f') },
  },
  {
    id: 'direct-message',
    label: 'Direct message',
    category: 'ooc',
    defaults: { light: pair('#4c1d95', '#ede9fe'), dark: pair('#ddd6fe', '#2c1a5c') },
  },
];

const colourPreferences = new Map<string, Preference<MessageColours>>();

function isColour(value: unknown): value is string {
  return typeof value === 'string' && /^#[0-9a-f]{6}$/i.test(value);
}

/** The stored colours of one catalogue type in one mode (`scarcity.messageColours.<mode>.<category>.<type>.v2`). */
export function colourPreference(type: MessageType, mode: ColourMode): Preference<MessageColours> {
  const key = `${mode}.${type.category}.${type.id}`;
  let preference = colourPreferences.get(key);
  if (!preference) {
    preference = {
      storageKey: `scarcity.messageColours.${key}.v2`,
      fallback: type.defaults[mode],
      parse: (stored) => {
        const saved = stored as Partial<MessageColours> | null;
        return saved && isColour(saved.fg) && isColour(saved.bg)
          ? { fg: saved.fg, bg: saved.bg }
          : undefined;
      },
    };
    colourPreferences.set(key, preference);
  }
  return preference;
}

/** The colours for a message of this category and type: the player's, else the default, else the category's. */
export function messageColours(category: MessageCategory, type: string): ModeColours {
  const known = MESSAGE_TYPES.find(
    (messageType) => messageType.category === category && messageType.id === type,
  );
  if (!known) return CATEGORY_COLOURS[category];
  return {
    light: readPreference(colourPreference(known, 'light')),
    dark: readPreference(colourPreference(known, 'dark')),
  };
}

/** The style of a message of this category and type; the browser picks the mode's colours. */
export function messageStyle(category: MessageCategory, type: string): CSSProperties {
  const { light, dark } = messageColours(category, type);
  return {
    color: `light-dark(${light.fg}, ${dark.fg})`,
    backgroundColor: `light-dark(${light.bg}, ${dark.bg})`,
  };
}

const levelPreferences = new Map<MessageCategory, Preference<number>>();

/** The minimum level shown in a category (`scarcity.minLevel.<category>.v1`, 0 to 11, default 5). */
export function minLevelPreference(category: MessageCategory): Preference<number> {
  let preference = levelPreferences.get(category);
  if (!preference) {
    preference = {
      storageKey: `scarcity.minLevel.${category}.v1`,
      fallback: DEFAULT_MIN_LEVEL,
      parse: (stored) =>
        typeof stored === 'number' &&
        Number.isInteger(stored) &&
        stored >= MIN_LEVEL &&
        stored <= MAX_LEVEL
          ? stored
          : undefined,
    };
    levelPreferences.set(category, preference);
  }
  return preference;
}

/** The category's minimum level outside React; a message is shown when its level is at least this. */
export function readMinLevel(category: MessageCategory): number {
  return readPreference(minLevelPreference(category));
}

/** The category's minimum level and its setter, for the Messages panel (#263) and the page. */
export function useMinLevel(category: MessageCategory): [number, (level: number) => void] {
  return usePreference(minLevelPreference(category));
}
