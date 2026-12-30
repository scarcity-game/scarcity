import { act, render } from '@testing-library/react';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { SpriteClock, SpriteClockContext } from './clock.ts';
import { reportGap, resetReportedGaps } from './gaps.ts';
import { appearanceFor, drawnAs } from './appearanceFixture.ts';
import { manifest } from './manifest.ts';
import { EntitySprite, SpriteIcon, SpriteSheets } from './Sprite.tsx';

function entity(fields: Record<string, unknown>): Resource {
  return {
    id: 'entity:1',
    resourceKind: 'entity',
    version: 1,
    children: [],
    radius: 0.5,
    ...fields,
  };
}
function inSvg(node: ReactNode) {
  return render(<svg>{node}</svg>);
}
function firstHref(container: Element) {
  return container.querySelector('use')?.getAttribute('href');
}

function hrefs(container: Element) {
  return [...container.querySelectorAll('use')].map((use) => use.getAttribute('href'));
}

describe('EntitySprite', () => {
  it('draws one use of the frame, with its colours, scaled to the radius', () => {
    const testEntity = entity({ ...drawnAs('statue') });
    const { container } = inSvg(<EntitySprite entity={testEntity} x={3} y={4} />);
    const group = container.querySelector<SVGGElement>('g.sprite')!;
    expect(group.getAttribute('transform')).toBe(`translate(3 4) scale(${0.5 / 16})`);
    expect(group.getAttribute('data-sprite-state')).toBe('static');
    expect(group.querySelectorAll('use')).toHaveLength(1);
    expect(firstHref(group)).toBe('#statue.static.0');
    expect(group.style.getPropertyValue('--sprite-body')).toBe(
      appearanceFor('statue').colours.body,
    );
  });

  it("sets a variable for each of the category's named slots", () => {
    const { container } = inSvg(
      <EntitySprite entity={entity({ ...drawnAs('goblin') })} x={0} y={0} />,
    );
    const group = container.querySelector<SVGGElement>('g.sprite')!;
    for (const [slot, colour] of Object.entries(appearanceFor('goblin').colours)) {
      expect(group.style.getPropertyValue(`--sprite-${slot}`)).toBe(colour);
    }
    expect(group.style.getPropertyValue('--sprite-skin')).toBe('#7f9a4a');
  });

  it('adds the appearance overlays as further uses', () => {
    const { container } = inSvg(
      <EntitySprite entity={entity({ ...drawnAs('stairs-up') })} x={0} y={0} />,
    );
    const hrefs = [...container.querySelectorAll('use')].map((use) => use.getAttribute('href'));
    expect(hrefs).toEqual(['#stairs.static.0', '#overlay.chevron-up']);
  });

  it('draws what it wears at its anchors, each in the item colours, and no worn item at an anchor its frame lacks', () => {
    const dagger = {
      overlay: 'dagger',
      colours: { body: '#c9ccd1', accent: '#8d8a84', detail: '#5a3d24' },
    };
    const goblin = { ...appearanceFor('goblin'), equipment: [dagger] };
    const { container } = inSvg(
      <EntitySprite entity={entity({ prototype: 'goblin', appearance: goblin })} x={0} y={0} />,
    );
    const worn = container.querySelector<SVGGElement>('g.sprite-worn')!;
    expect(worn.style.getPropertyValue('--sprite-body')).toBe('#c9ccd1');
    const use = worn.querySelector('use')!;
    expect(use.getAttribute('href')).toBe('#overlay.dagger');
    const [x, y] = manifest.categories.humanoid!.states.idle!.anchors![0]!['hand.main']!;
    expect(use.getAttribute('transform')).toMatch(new RegExp(`^translate\\(${x} ${y}\\)`));

    const mouse = { ...appearanceFor('mouse'), equipment: [dagger] };
    const bare = inSvg(
      <EntitySprite entity={entity({ prototype: 'mouse', appearance: mouse })} x={0} y={0} />,
    );
    expect(bare.container.querySelector('g.sprite-worn use')).toBeNull();
  });

  it("draws a pair of gloves on each hand, and marks a fine piece once, in the mark's own colours", () => {
    const gloves = {
      overlay: 'gloves',
      colours: { body: '#7a5534', detail: '#5e3f25' },
      quality: 'fine',
    };
    const sword = {
      overlay: 'short-sword',
      colours: { body: '#c9ccd1', accent: '#8d8a84', detail: '#5a3d24' },
    };
    const goblin = { ...appearanceFor('goblin'), equipment: [sword, gloves] };
    const { container } = inSvg(
      <EntitySprite entity={entity({ prototype: 'goblin', appearance: goblin })} x={0} y={0} />,
    );

    const hrefs = [...container.querySelectorAll('g.sprite-worn > use')].map((use) =>
      use.getAttribute('href'),
    );
    expect(hrefs).toEqual(['#overlay.short-sword', '#overlay.gloves', '#overlay.gloves']);
    const marks = [...container.querySelectorAll<SVGGElement>('g.sprite-quality')];
    expect(marks).toHaveLength(1);
    expect(marks[0]!.querySelector('use')!.getAttribute('href')).toBe('#quality.fine');
    expect(marks[0]!.style.getPropertyValue('--sprite-body')).toBe(
      manifest.qualities.fine!.colours.body,
    );
  });

  it('shows the state of the action and of the log', () => {
    const step = entity({ ...drawnAs('mouse'), actionInProgress: { type: 'step' } });
    const moving = inSvg(<EntitySprite entity={step} x={0} y={0} />);
    expect(firstHref(moving.container)).toMatch(/^#rodent\.moving\./);
    const hit = inSvg(<EntitySprite entity={step} effect="damage" x={0} y={0} />);
    expect(firstHref(hit.container)).toMatch(/^#rodent\.acted-upon\./);
    // The effect's icon, in its own colours, on the frame's impact anchor.
    const effect = hit.container.querySelector('.sprite-effect');
    expect(effect?.querySelector('use')?.getAttribute('href')).toBe('#effect.physical');
    expect(effect?.getAttribute('transform')).toMatch(/^translate\(/);
  });

  it('draws a tiny creature at the minimum size', () => {
    const testEntity = entity({ ...drawnAs('mouse'), radius: 0.015 });
    const { container } = inSvg(<EntitySprite entity={testEntity} x={0} y={0} />);
    const transform = container.querySelector('g.sprite')?.getAttribute('transform');
    expect(transform).toBe(`translate(0 0) scale(${0.15 / 16})`);
  });
});

describe('EntitySprite: fallback', () => {
  beforeEach(() => resetReportedGaps());
  afterEach(() => vi.restoreAllMocks());

  it('draws a disc in the category colour, and logs the gap once however often it draws', () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {});
    const testEntity = entity({ prototype: 'humanoid' });
    const first = inSvg(<EntitySprite entity={testEntity} x={0} y={0} />);
    inSvg(<EntitySprite entity={testEntity} x={1} y={1} />);
    first.rerender(
      <svg>
        <EntitySprite entity={testEntity} x={2} y={2} />
      </svg>,
    );
    const disc = first.container.querySelector('circle.sprite-disc');
    expect(disc?.getAttribute('fill')).toBe(manifest.categories.humanoid!.fallbackColor);
    expect(warn).toHaveBeenCalledTimes(1);
  });

  it('logs each distinct gap, and the same one only once', () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {});
    reportGap('a');
    reportGap('a');
    reportGap('b');
    expect(warn).toHaveBeenCalledTimes(2);
  });
});

describe('animated frames', () => {
  beforeEach(() => vi.useFakeTimers());
  afterEach(() => vi.useRealTimers());

  it('steps through the frames as the clock runs', () => {
    let wall = 0;
    const clock = new SpriteClock(() => wall);
    clock.configure({ running: true, rate: 1 });
    const testEntity = entity({ ...drawnAs('mouse'), actionInProgress: { type: 'step' } });
    const { container } = render(
      <SpriteClockContext.Provider value={clock}>
        <svg>
          <EntitySprite entity={testEntity} x={0} y={0} />
        </svg>
      </SpriteClockContext.Provider>,
    );
    const seen = new Set<string | null | undefined>();
    for (let i = 0; i < 20; i += 1) {
      act(() => {
        wall += 60;
        vi.advanceTimersByTime(60);
      });
      seen.add(firstHref(container));
    }
    expect(seen.size).toBe(manifest.categories.rodent!.states.moving!.frames.length);
  });
});

describe('scenery with several shapes', () => {
  beforeEach(() => vi.useFakeTimers());
  afterEach(() => vi.useRealTimers());

  it('shows one of them by its id, the same one as time passes and in its icon', () => {
    let wall = 0;
    const clock = new SpriteClock(() => wall);
    clock.configure({ running: true, rate: 1 });
    const stains = Array.from({ length: 20 }, (_, i) =>
      entity({ ...drawnAs('floor-stain'), id: `entity:${i}` }),
    );
    const { container } = render(
      <SpriteClockContext.Provider value={clock}>
        <svg>
          {stains.map((stain) => (
            <EntitySprite key={stain.id} entity={stain} x={0} y={0} />
          ))}
        </svg>
      </SpriteClockContext.Provider>,
    );
    const shown = hrefs(container);
    act(() => {
      wall += 1000;
      vi.advanceTimersByTime(1000);
    });

    expect(hrefs(container)).toEqual(shown);
    const icons = render(stains.map((stain) => <SpriteIcon key={stain.id} entity={stain} />));
    expect(hrefs(icons.container)).toEqual(shown);
    const { frames } = manifest.categories['floor-stain']!.states.static!;
    expect(new Set(shown)).toEqual(new Set(frames.map((frame) => `#${frame}`)));
  });
});

describe('remains', () => {
  const corpse = entity({ prototype: 'corpse', of: 'goblin', appearance: appearanceFor('goblin') });

  it('are marked with sprite-remains in the room and in an icon, so the stylesheet greys them', () => {
    const room = inSvg(<EntitySprite entity={corpse} x={1} y={1} />);
    expect(room.container.querySelector('g.sprite-remains')).not.toBeNull();
    const icon = render(<SpriteIcon entity={corpse} />);
    expect(icon.container.querySelector('g.sprite-remains')).not.toBeNull();
    const live = render(<SpriteIcon entity={entity({ ...drawnAs('goblin') })} />);
    expect(live.container.querySelector('.sprite-remains')).toBeNull();
  });
});

describe('SpriteIcon and SpriteSheets', () => {
  it('shows the idle frame in its colours, or a disc', () => {
    const icon = render(<SpriteIcon entity={entity({ ...drawnAs('mouse') })} />);
    expect(firstHref(icon.container)).toBe('#rodent.idle.0');
    const gap = render(<SpriteIcon entity={entity({ prototype: 'no-such-prototype' })} />);
    expect(gap.container.querySelector('svg')?.getAttribute('data-icon')).toBe('disc');
  });

  it('inlines every symbol the manifest names', () => {
    const { container } = render(<SpriteSheets />);
    const ids = new Set([...container.querySelectorAll('symbol')].map((symbol) => symbol.id));
    for (const category of Object.values(manifest.categories)) {
      for (const state of Object.values(category.states)) {
        for (const frame of state.frames) expect(ids.has(frame)).toBe(true);
      }
    }
    for (const overlay of Object.values(manifest.overlays))
      expect(ids.has(typeof overlay === 'string' ? overlay : overlay.symbol)).toBe(true);
    for (const { symbol } of Object.values(manifest.effects.kinds))
      expect(ids.has(symbol)).toBe(true);
  });
});

describe('a stash', () => {
  const stash = entity({ ...drawnAs('stash'), prototype: 'stash' });
  const item = { overlay: 'flask', colours: { body: '#e04858' }, quality: 'fine' };

  it('is drawn as the item it shows, marked when there is more', () => {
    const { container } = inSvg(
      <EntitySprite entity={stash} stash={{ item, more: true }} x={0} y={0} />,
    );
    const symbols = [...container.querySelectorAll('use')].map((use) => use.getAttribute('href'));
    expect(symbols).toEqual(['#item.flask', '#quality.fine']);
    expect(container.querySelector('.sprite-more')).not.toBeNull();
  });

  it('is a sack while its items are unknown', () => {
    const { container } = inSvg(<EntitySprite entity={stash} x={0} y={0} />);
    expect(container.querySelector('use')?.getAttribute('href')).toBe('#stash.static.0');
  });
});
