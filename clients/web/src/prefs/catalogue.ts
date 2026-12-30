import { PICK_UP_KINDS, type PickUpKind } from '../api/way.ts';
import { DEFAULT_ANIMATION_MS, SKIP_ANIMATION } from '../game/animation.ts';
import { STOP_DISTANCES, type CreatureClick } from '../game/control/creatureClick.ts';
import { CHILD_ORDERS, type ChildOrder } from '../inspector/childOrder.ts';
import { booleanPreference, choicePreference, subsetPreference, type Preference } from './store.ts';

/** Every preference the client has. Code reads one with `readPreference` or `usePreference`. */
export const ANIMATION_DURATIONS = [
  { value: 250, label: '250 ms' },
  { value: DEFAULT_ANIMATION_MS, label: '500 ms' },
  { value: 1000, label: '1 s' },
  { value: 2000, label: '2 s' },
  { value: SKIP_ANIMATION, label: 'Off (skip)' },
] as const;

export const PREFS = {
  /** How long each advance plays (ms), whatever game time it spans, or 0 to snap to the end state. */
  animationDuration: choicePreference<number>(
    'scarcity.animationDuration.v1',
    DEFAULT_ANIMATION_MS,
    ANIMATION_DURATIONS.map((duration) => duration.value),
  ),
  /** With more than one advance waiting, the older ones snap to their end state (off: every action plays). */
  skipBacklog: booleanPreference('scarcity.skipBacklog.v1'),
  /** The map outlines every floor cell under the walls, and a click on one inspects it. */
  showFloorCells: booleanPreference('scarcity.showFloorCells.v1'),
  /** The inspector's list of an area leaves out what the user's entity doesn't see now; chosen there too. */
  childrenInSight: booleanPreference('scarcity.childrenInSight.v1'),
  /** The list of what is near is hidden; chosen by its button. */
  nearbyHidden: booleanPreference('scarcity.nearbyHidden.v1'),
  /** The log under the actions is hidden; chosen there, or by its button. */
  logHidden: booleanPreference('scarcity.logHidden.v1'),
  /** What a right click on a creature does; chosen among the action settings. */
  creatureClick: choicePreference<CreatureClick>('scarcity.creatureClick.v1', 'strike', [
    'strike',
    'throw',
    ...STOP_DISTANCES,
  ]),
  /** What a walk picks up in passing, and Collect goes for. */
  pickUp: subsetPreference<PickUpKind>(
    'scarcity.pickUp.v1',
    ['throwable', 'potion', 'jewellery'],
    PICK_UP_KINDS,
  ),
  /** What the inspector's list of an area is sorted by; chosen there, not in the dialog. */
  childOrder: choicePreference<ChildOrder>(
    'scarcity.childOrder.v1',
    'kind',
    CHILD_ORDERS.map(({ value }) => value),
  ),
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

/** Any of a few things. */
export interface SubsetItem {
  kind: 'subset';
  preference: Preference<readonly PickUpKind[]>;
  label: string;
  hint: string;
  options: readonly { value: PickUpKind; label: string }[];
}

export type PreferenceItem = SwitchItem | ChoiceItem | SubsetItem;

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
        preference: PREFS.animationDuration,
        label: 'Animation duration',
        hint: 'How long each turn takes to play, however much game time it covers: actions start at their place in it and overlap. Off jumps every turn straight to its end.',
        options: ANIMATION_DURATIONS,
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
    title: 'Walking',
    items: [
      {
        kind: 'subset',
        preference: PREFS.pickUp,
        label: 'Pick up in passing',
        hint: 'A walk stops for these where they lie on its way, a second each, while no creature is in sight. Collect walks to them. What you dropped yourself stays there.',
        options: [
          { value: 'throwable', label: 'What is made to be thrown' },
          { value: 'potion', label: 'Potions' },
          { value: 'jewellery', label: 'Jewellery' },
          { value: 'weapon', label: 'Other weapons' },
          { value: 'armour', label: 'Armour and shields' },
          { value: 'other', label: 'Everything else' },
        ],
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
