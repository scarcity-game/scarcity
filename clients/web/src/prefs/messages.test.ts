import { beforeEach, describe, expect, it } from 'vitest';
import {
  CATEGORY_COLOURS,
  DEFAULT_MIN_LEVEL,
  MESSAGE_TYPES,
  colourPreference,
  messageColours,
  minLevelPreference,
  readMinLevel,
} from './messages.ts';
import { writePreference } from './store.ts';

function luminance(hex: string): number {
  function channel(i: number): number {
    const channel = parseInt(hex.slice(1 + 2 * i, 3 + 2 * i), 16) / 255;
    return channel <= 0.03928 ? channel / 12.92 : ((channel + 0.055) / 1.055) ** 2.4;
  }
  return 0.2126 * channel(0) + 0.7152 * channel(1) + 0.0722 * channel(2);
}
function contrast(first: string, second: string): number {
  const [x, y] = [luminance(first), luminance(second)];
  return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
}

const DEFAULTS = [
  ...MESSAGE_TYPES.map(({ category, id, defaults }) => [`${category}/${id}`, defaults] as const),
  ...Object.entries(CATEGORY_COLOURS),
];

describe('message catalogue', () => {
  it.each(DEFAULTS)('default colours of %s read well in both modes', (_name, { light, dark }) => {
    expect(contrast(light.fg, light.bg)).toBeGreaterThanOrEqual(4.5);
    expect(contrast(dark.fg, dark.bg)).toBeGreaterThanOrEqual(4.5);
  });

  it.each(DEFAULTS)('default colours of %s are no bright bar in dark mode', (_name, { dark }) => {
    expect(contrast(dark.bg, '#ffffff')).toBeGreaterThanOrEqual(4.5);
  });

  it('has unique ids per category', () => {
    const keys = MESSAGE_TYPES.map((messageType) => `${messageType.category}/${messageType.id}`);
    expect(new Set(keys).size).toBe(keys.length);
  });
});

describe('message preferences', () => {
  beforeEach(() => window.localStorage.clear());

  it('minimum level defaults to 5 and stores only other values', () => {
    expect(readMinLevel('game')).toBe(DEFAULT_MIN_LEVEL);
    const pref = minLevelPreference('game');
    writePreference(pref, 2);
    expect(readMinLevel('game')).toBe(2);
    expect(window.localStorage.getItem('scarcity.minLevel.game.v1')).toBe('2');
    writePreference(pref, 5);
    expect(window.localStorage.getItem('scarcity.minLevel.game.v1')).toBeNull();
  });

  it('ignores a stored level outside 0 to 11', () => {
    window.localStorage.setItem('scarcity.minLevel.server.v1', '12');
    expect(readMinLevel('server')).toBe(DEFAULT_MIN_LEVEL);
    window.localStorage.setItem('scarcity.minLevel.server.v1', '"x"');
    expect(readMinLevel('server')).toBe(DEFAULT_MIN_LEVEL);
  });

  it('messageColours gives the default, the player choice, or the category fallback', () => {
    const death = MESSAGE_TYPES.find((messageType) => messageType.id === 'death')!;
    expect(messageColours('game', 'death')).toEqual(death.defaults);
    const chosen = { fg: '#000000', bg: '#ffffff' };
    writePreference(colourPreference(death, 'light'), chosen);
    expect(messageColours('game', 'death')).toEqual({ light: chosen, dark: death.defaults.dark });
    expect(messageColours('game', 'no-such-type')).toEqual(CATEGORY_COLOURS.game);
    expect(messageColours('client', 'death')).toEqual(CATEGORY_COLOURS.client);
  });

  it('forgets the colours chosen before there was a pair for each mode', () => {
    const old = JSON.stringify({ fg: '#000000', bg: '#ffffff' });
    window.localStorage.setItem('scarcity.messageColours.server.system.v1', old);
    const system = MESSAGE_TYPES.find((messageType) => messageType.id === 'system')!;
    expect(messageColours('server', 'system')).toEqual(system.defaults);
  });

  it('ignores stored colours that are not #rrggbb', () => {
    const system = MESSAGE_TYPES.find((messageType) => messageType.id === 'system')!;
    window.localStorage.setItem(
      'scarcity.messageColours.light.server.system.v2',
      JSON.stringify({ fg: 'red', bg: '#ffffff' }),
    );
    expect(messageColours('server', 'system')).toEqual(system.defaults);
  });
});
