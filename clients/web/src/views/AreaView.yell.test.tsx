import { act, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { GOBLIN, goTo, openMap, stubSocket, walkWorld } from '../test/walkWorld.ts';

const actions = ['step', 'wait', 'yell'];
const YELL = { type: 'yell', params: {} };

beforeEach(stubSocket);
afterEach(() => vi.unstubAllGlobals());

async function aWhile() {
  await act(() => new Promise((resolve) => setTimeout(resolve, 80)));
}
function yellButton() {
  return screen.getByRole('button', { name: 'Yell' });
}

describe('yelling', () => {
  it('is posted by its button', async () => {
    const world = walkWorld({ me: { actions } });
    await openMap();
    fireEvent.click(yellButton());
    await waitFor(() => expect(world.otherActions).toEqual([YELL]));
  });

  it('is posted once by its key, however long it is held', async () => {
    const world = walkWorld({ me: { actions } });
    const { svg } = await openMap();
    fireEvent.keyDown(svg, { key: 'y' });
    fireEvent.keyDown(svg, { key: 'y', repeat: true });
    await aWhile();
    expect(world.otherActions).toEqual([YELL]);
  });

  it('leaves the letter to form fields, and to shortcuts with a modifier', async () => {
    const world = walkWorld({ me: { actions } });
    const { svg } = await openMap();
    fireEvent.keyDown(screen.getByLabelText('Wait for'), { key: 'y' });
    fireEvent.keyDown(svg, { key: 'y', ctrlKey: true });
    await aWhile();
    expect(world.otherActions).toEqual([]);
  });

  it('waits for my turn', async () => {
    const world = walkWorld({ me: { actions }, active: GOBLIN });
    const { svg } = await openMap();
    expect(yellButton()).toBeDisabled();
    fireEvent.keyDown(svg, { key: 'y' });
    await aWhile();
    expect(world.otherActions).toEqual([]);
  });

  it('does not cut into a walk', async () => {
    const world = walkWorld({ me: { actions }, onStep: () => new Promise(() => {}) });
    const { svg } = await openMap();
    goTo(svg, 5, 0);
    await waitFor(() => expect(world.steps).toHaveLength(1));
    expect(yellButton()).toBeDisabled();
    fireEvent.keyDown(svg, { key: 'y' });
    await aWhile();
    expect(world.otherActions).toEqual([]);
  });

  it('is not offered to a character made before there was yelling', async () => {
    const world = walkWorld();
    const { svg } = await openMap();
    expect(screen.queryByRole('button', { name: 'Yell' })).toBeNull();
    fireEvent.keyDown(svg, { key: 'y' });
    await aWhile();
    expect(world.otherActions).toEqual([]);
  });
});
