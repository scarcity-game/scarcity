import { act, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { GOBLIN, mobAt, openMap, stubSocket, walkWorld } from '../test/walkWorld.ts';

beforeEach(stubSocket);
afterEach(() => vi.unstubAllGlobals());

async function aWhile() {
  await act(() => new Promise((resolve) => setTimeout(resolve, 80)));
}

describe('the arrow keys, with a character of mine here', () => {
  it('step 1 m without any mode, a mob in sight or not, and never pan', async () => {
    const world = walkWorld({ others: [mobAt(24, 20)] });
    const { svg } = await openMap();
    fireEvent.keyDown(svg, { key: 'ArrowUp' });
    await waitFor(() => expect(world.steps).toEqual([{ x: 20, y: 21 }]));
    expect(screen.getByRole('button', { name: 'Centre' })).toHaveAttribute('aria-pressed', 'true');
    expect(svg).toHaveAttribute('aria-keyshortcuts', '+ - 0');
  });

  it('post once for a turn, however fast they come', async () => {
    const world = walkWorld();
    await openMap();
    act(() => {
      const press = { key: 'ArrowRight', bubbles: true };
      document.body.dispatchEvent(new KeyboardEvent('keydown', press));
      document.body.dispatchEvent(new KeyboardEvent('keydown', press));
    });
    await aWhile();
    expect(world.steps).toEqual([{ x: 21, y: 20 }]);
  });

  it('do nothing when it is not my turn, and still do not pan', async () => {
    const world = walkWorld({ active: GOBLIN });
    const { svg } = await openMap();
    const box = svg.getAttribute('viewBox');
    fireEvent.keyDown(svg, { key: 'ArrowRight' });
    await aWhile();
    expect(world.steps).toHaveLength(0);
    expect(svg.getAttribute('viewBox')).toBe(box);
  });

  it('are left to form fields, splitters and tabs, and to shortcuts with a modifier', async () => {
    const world = walkWorld();
    const { svg } = await openMap();
    fireEvent.keyDown(screen.getByLabelText('Wait for'), { key: 'ArrowDown' });
    for (const splitter of screen.getAllByRole('separator')) {
      fireEvent.keyDown(splitter, { key: 'ArrowUp' });
      fireEvent.keyDown(splitter, { key: 'ArrowLeft' });
    }
    fireEvent.keyDown(screen.getAllByRole('tab')[0]!, { key: 'ArrowRight' });
    fireEvent.keyDown(svg, { key: 'ArrowUp', altKey: true });
    await aWhile();
    expect(world.steps).toHaveLength(0);
  });

  it('pan the map for a spectator', async () => {
    const world = walkWorld({ me: { controller: { kind: 'user', sub: 'somebody else' } } });
    const { svg } = await openMap();
    const box = svg.getAttribute('viewBox');
    fireEvent.keyDown(svg, { key: 'ArrowRight' });
    expect(svg.getAttribute('viewBox')).not.toBe(box);
    expect(svg.getAttribute('aria-keyshortcuts')).toContain('ArrowRight');
    await aWhile();
    expect(world.steps).toHaveLength(0);
  });
});
