import { DEFAULT_ANIMATION_SPEED, SKIP_ANIMATION } from '../game/animation.ts';
import { booleanPreference, choicePreference, type Preference } from './store.ts';

/** Every preference the client has. Code reads one with `readPreference` or `usePreference`. */
export const ANIMATION_SPEEDS = [
  { value: 0.5, label: 'Slow' },
  { value: 1, label: 'Normal' },
  { value: DEFAULT_ANIMATION_SPEED, label: 'Fast' },
  { value: 4, label: 'Very fast' },
  { value: SKIP_ANIMATION, label: 'Off (skip)' },
] as const;

export const PREFS = {
  /** How fast an advance plays: a multiple of the 250 ms beat, or 0 to snap to the end state. */
  animationSpeed: choicePreference<number>(
    'scarcity.animationSpeed.v1',
    DEFAULT_ANIMATION_SPEED,
    ANIMATION_SPEEDS.map((s) => s.value),
  ),
  /** With more than one advance waiting, the older ones snap to their end state (off: every action plays). */
  skipBacklog: booleanPreference('scarcity.skipBacklog.v1'),
  /** The map outlines every floor cell under the walls, and a click on one inspects it. */
  showFloorCells: booleanPreference('scarcity.showFloorCells.v1'),
};

/**
 * How the preferences dialog shows a preference. One kind per control; a new kind (a choice, a
 * slider) is a new member here and a new control in `PreferencesDialog.tsx`.
 */
export interface SwitchItem {
  kind: 'switch';
  preference: Preference<boolean>;
  label: string;
  hint: string;
}

export interface ChoiceItem {
  kind: 'choice';
  preference: Preference<number>;
  label: string;
  hint: string;
  options: readonly { value: number; label: string }[];
}

export type PreferenceItem = SwitchItem | ChoiceItem;

export interface PreferenceSection {
  title: string;
  items: PreferenceItem[];
}

/** The preferences dialog, top to bottom. */
export const PREFERENCE_SECTIONS: PreferenceSection[] = [
  {
    title: 'Animation',
    items: [
      {
        kind: 'choice',
        preference: PREFS.animationSpeed,
        label: 'Animation speed',
        hint: 'How fast actions play. Off jumps every action straight to its end.',
        options: ANIMATION_SPEEDS,
      },
      {
        kind: 'switch',
        preference: PREFS.skipBacklog,
        label: 'Skip animations when behind',
        hint: 'When actions arrive faster than they animate, jump the older ones to their end (no effect while animation is off).',
      },
    ],
  },
  {
    title: 'Map',
    items: [
      {
        kind: 'switch',
        preference: PREFS.showFloorCells,
        label: 'Show floor cells',
        hint: 'Outline every floor cell under the walls; click one to inspect it.',
      },
    ],
  },
];
