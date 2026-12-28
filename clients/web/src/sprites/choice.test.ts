import { describe, expect, it, vi } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import {
  MIN_RADIUS,
  MIN_STASH_RADIUS,
  NEUTRAL_COLOR,
  appearanceOf,
  drawnRadius,
  effectIcon,
  frameIndex,
  lookOf,
  mix,
  overlayPlacements,
  phaseOf,
  remainsOf,
  spriteScale,
  stateOf,
} from './choice.ts';
import { appearanceFor, drawnAs, gameAppearances } from './appearanceFixture.ts';
import { manifest } from './manifest.ts';

function entity(fields: Record<string, unknown> = {}): Resource {
  return {
    id: 'entity:1',
    resourceKind: 'entity',
    version: 1,
    children: [],
    ...fields,
  };
}

function doing(type: string) {
  return { actionInProgress: { type, start: 1, end: 2 } };
}
const ALL = manifest.categories.humanoid!.states;

describe('stateOf: from actionInProgress', () => {
  it.each([
    ['step', 'moving'],
    ['fly', 'moving'],
    ['throw', 'acting'],
    ['traverse', 'acting'],
    ['wait', 'idle'],
    ['sleep', 'idle'],
    ['decay', 'idle'],
  ])('%s is %s', (type, state) => {
    expect(stateOf(entity(doing(type)), undefined, ALL)).toBe(state);
  });

  it('is idle with no action in progress', () => {
    expect(stateOf(entity(), undefined, ALL)).toBe('idle');
  });
});

describe('stateOf: from the log', () => {
  it('shows acted-upon for the target of an effect, even while moving', () => {
    const mover = entity(doing('step'));
    expect(stateOf(mover, new Map([['entity:1', 'damage']]), ALL)).toBe('acted-upon');
    expect(stateOf(mover, new Map([['entity:2', 'damage']]), ALL)).toBe('moving');
  });

  it('falls back to idle when the category lacks the state, then to static', () => {
    const stone = manifest.categories.stone!.states;
    expect(stateOf(entity(doing('throw')), undefined, stone)).toBe('idle');
    expect(stateOf(entity(), new Map([['entity:1', 'damage']]), stone)).toBe('idle');
    const pillar = manifest.categories.pillar!.states;
    expect(stateOf(entity(doing('step')), undefined, pillar)).toBe('static');
  });
});

describe('appearanceOf', () => {
  it("is the appearance the game wrote on the entity, not its prototype's", () => {
    const goblin = appearanceFor('goblin');
    expect(appearanceOf(entity({ prototype: 'mouse', appearance: goblin }))).toBe(goblin);
  });

  it('is none for an entity without one, or with something that is not one', () => {
    expect(appearanceOf(entity({ prototype: 'goblin' }))).toBeUndefined();
    expect(appearanceOf(entity({ appearance: 'goblin' }))).toBeUndefined();
    expect(appearanceOf(entity({ appearance: { category: 'humanoid' } }))).toBeUndefined();
  });
});

describe('lookOf: fallback', () => {
  it('gives every appearance of the game its sprite', () => {
    for (const [prototype, appearance] of Object.entries(gameAppearances)) {
      expect(lookOf(entity({ prototype, appearance }), manifest).kind).toBe('sprite');
    }
  });

  it('draws a prototype that names a category as a disc in its colour, and reports it', () => {
    const gap = vi.fn();
    const look = lookOf(entity({ prototype: 'humanoid' }), manifest, gap);
    expect(look).toEqual({ kind: 'disc', color: manifest.categories.humanoid!.fallbackColor });
    expect(gap).toHaveBeenCalledTimes(1);
  });

  it('draws any other prototype, and an entity without one, as a neutral disc', () => {
    const gap = vi.fn();
    const neutral = { kind: 'disc', color: NEUTRAL_COLOR };
    expect(lookOf(entity({ prototype: 'no-such-prototype' }), manifest, gap)).toEqual(neutral);
    expect(lookOf(entity(), manifest, gap)).toEqual(neutral);
    expect(gap).toHaveBeenCalledTimes(2);
  });

  it('draws an appearance of an unknown category as a neutral disc', () => {
    const appearance = { ...appearanceFor('pebble'), category: 'no-such-category' };
    const gap = vi.fn();
    expect(lookOf(entity({ prototype: 'ghost', appearance }), manifest, gap)).toEqual({
      kind: 'disc',
      color: NEUTRAL_COLOR,
    });
    expect(gap).toHaveBeenCalledWith(expect.stringContaining('no-such-category'));
  });

  it('draws the placeholder as a neutral disc without reporting a gap', () => {
    const gap = vi.fn();
    expect(lookOf(entity({ prototype: 'placeholder' }), manifest, gap).kind).toBe('disc');
    expect(gap).not.toHaveBeenCalled();
  });
});

describe('scaling by radius', () => {
  it('scales the sprite circle (radius 16 of the grid) to the entity radius', () => {
    expect(spriteScale(entity({ radius: 0.5 }), 32)).toBe(0.5 / 16);
    expect(spriteScale(entity({ radius: 2 }), 32)).toBe(2 / 16);
  });

  it('never draws under the minimum, so a pebble (0.015 m) stays visible', () => {
    expect(drawnRadius(entity({ radius: 0.015 }))).toBe(MIN_RADIUS);
    expect(drawnRadius(entity({}))).toBe(MIN_RADIUS);
    expect(drawnRadius(entity({ radius: -1 }))).toBe(MIN_RADIUS);
    expect(drawnRadius(entity({ radius: 0.3 }))).toBe(0.3);
  });

  it('draws a stash large enough to tell its item', () => {
    const stash = { prototype: 'stash' };
    expect(drawnRadius(entity({ ...stash, radius: 0.1 }))).toBe(MIN_STASH_RADIUS);
    expect(drawnRadius(entity({ ...stash, radius: 0.7 }))).toBe(0.7);
  });
});

describe('frames', () => {
  const state = { frames: ['a', 'b', 'c', 'd'], frameMs: 120 };

  it('loops through the frames at frameMs', () => {
    const at = [0, 119, 120, 360, 480, 600].map((ms) => frameIndex(state, ms));
    expect(at).toEqual([0, 0, 1, 3, 0, 1]);
  });

  it('shows frame 0 of a static state, and shifts by phase', () => {
    expect(frameIndex({ frames: ['s'], frameMs: 0 }, 5000)).toBe(0);
    expect(frameIndex(state, 0, 240)).toBe(2);
  });

  it('gives an id a stable phase inside the span', () => {
    expect(phaseOf('entity:1', 480)).toBe(phaseOf('entity:1', 480));
    expect(phaseOf('entity:1', 480)).toBeLessThan(480);
    expect(phaseOf('x', 0)).toBe(0);
  });
});

describe('overlayPlacements', () => {
  it('draws an unanchored overlay where it is', () => {
    expect(overlayPlacements('overlay.hood', {})).toEqual([
      { symbol: 'overlay.hood', transform: undefined },
    ]);
  });

  it('moves an anchored overlay from its rest point to the frame anchor, turned by the angle difference', () => {
    const hood = { symbol: 'overlay.hood', anchor: 'head', at: [1, -9.5] as [number, number] };
    expect(overlayPlacements(hood, { head: [1, -9.5] })[0]?.transform).toBe(
      'translate(1 -9.5) translate(-1 9.5)',
    );
    expect(overlayPlacements(hood, { head: [3, -8, 20] })[0]?.transform).toBe(
      'translate(3 -8) rotate(20) translate(-1 9.5)',
    );
  });

  it('leaves out an overlay whose anchor the frame lacks', () => {
    expect(overlayPlacements({ symbol: 'overlay.hood', anchor: 'head', at: [0, 0] }, {})).toEqual(
      [],
    );
  });

  it('draws a pair of gloves on both hands, and one on the hand the frame has when it lacks the other', () => {
    const gloves = {
      symbol: 'overlay.gloves',
      anchor: ['hand.main', 'hand.off'],
      at: [0, 0, 0] as [number, number, number],
    };
    const frame = {
      'hand.main': [9, 4, 56] as [number, number, number],
      'hand.off': [-7, 4, 117] as [number, number, number],
    };
    expect(overlayPlacements(gloves, frame).map((placement) => placement.transform)).toEqual([
      'translate(9 4) rotate(56) translate(0 0)',
      'translate(-7 4) rotate(117) translate(0 0)',
    ]);
    expect(overlayPlacements(gloves, { 'hand.off': frame['hand.off'] })).toHaveLength(1);
  });

  it("puts the quality mark at the overlay's mark point, turned with it", () => {
    const sword = {
      symbol: 'overlay.short-sword',
      anchor: 'hand.main',
      at: [0, 0, 0] as [number, number, number],
      mark: [7, 0] as [number, number],
    };
    expect(overlayPlacements(sword, { 'hand.main': [9, 4, 56] })[0]?.markTransform).toBe(
      'translate(9 4) rotate(56) translate(0 0) translate(7 0)',
    );
    expect(
      overlayPlacements({ ...sword, mark: undefined }, { 'hand.main': [9, 4] })[0],
    ).not.toHaveProperty('markTransform');
  });
});

describe('effectIcon', () => {
  it('picks the kind of the effect type, else the default kind', () => {
    const magicManifest = {
      ...manifest,
      effects: { ...manifest.effects, types: { fireball: 'magic' } },
    };
    expect(effectIcon(magicManifest, 'fireball').symbol).toBe('effect.magic');
    expect(effectIcon(magicManifest, 'melee-attack').symbol).toBe('effect.physical');
  });
});

describe('remainsOf: a dead creature drawn from its appearance', () => {
  const goblin = appearanceFor('goblin');
  function corpse(prototype: string, fields: Record<string, unknown> = {}) {
    return entity({
      id: 'entity:corpse-7',
      prototype,
      of: 'goblin',
      appearance: goblin,
      ...fields,
    });
  }

  it("draws a corpse in one of its category's dead poses, tinted for its stage", () => {
    const look = remainsOf(corpse('corpse'), manifest)!;
    expect(manifest.categories.humanoid!.states.dead!.frames).toContain(look.frame);
    const { tint } = manifest.remains.corpse!;
    expect(look.colours.skin).toBe(mix(goblin.colours.skin!, tint.colour, tint.amount));
    expect(look.turn).toBeGreaterThanOrEqual(0);
    expect(look.turn).toBeLessThan(360);
  });

  it('keeps the pose and turn of one corpse, and tints a rotten one further', () => {
    const fresh = remainsOf(corpse('corpse'), manifest)!;
    const rotten = remainsOf(corpse('rotten-corpse'), manifest)!;
    expect(rotten.frame).toBe(fresh.frame);
    expect(rotten.turn).toBe(fresh.turn);
    expect(rotten.colours.primary).not.toBe(fresh.colours.primary);
  });

  it('draws bones in the bones poses, in the bone colour', () => {
    const look = remainsOf(corpse('bones'), manifest)!;
    expect(manifest.categories.humanoid!.states.bones!.frames).toContain(look.frame);
    expect(look.colours.bone).toBe(manifest.remains.bones!.colours!.bone);
  });

  it('lies a category with no remains poses down in its first idle frame', () => {
    const ghost = { category: 'spectre', colours: {}, overlays: [] };
    const look = remainsOf(corpse('corpse', { of: 'ghost', appearance: ghost }), manifest)!;
    expect(look.frame).toBe(manifest.categories.spectre!.states.idle!.frames[0]);
    expect(look.turn).toBe(90);
  });

  it('is nothing for a living entity, or a corpse without an appearance', () => {
    expect(remainsOf(entity(drawnAs('goblin')), manifest)).toBeUndefined();
    expect(remainsOf(corpse('corpse', { appearance: undefined }), manifest)).toBeUndefined();
    expect(lookOf(corpse('corpse'), manifest).kind).toBe('remains');
  });
});

describe('mix', () => {
  it('moves each channel toward the target by the amount', () => {
    expect(mix('#000000', '#ffffff', 0)).toBe('#000000');
    expect(mix('#000000', '#ffffff', 1)).toBe('#ffffff');
    expect(mix('#204060', '#406080', 0.5)).toBe('#305070');
  });
});
