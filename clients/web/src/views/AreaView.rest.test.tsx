import { act, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { GOBLIN, ME, mobAt, openMap, stubSocket, walkWorld } from '../test/walkWorld.ts';

const actions = ['step', 'rest', 'wait'];

beforeEach(stubSocket);
afterEach(() => vi.unstubAllGlobals());

type World = ReturnType<typeof walkWorld>;

/** What the advance did reaches the client: the game time, and the character with `hp`. */
function arrives(world: World, version: number, time: number, hp: number) {
  world.changeArea({ set: { time } });
  world.send([{ id: ME, resourceKind: 'entity', version, set: { hp } }]);
}
async function aWhile() {
  await act(() => new Promise((resolve) => setTimeout(resolve, 80)));
}

describe('resting', () => {
  it('takes the place of waiting, for the time chosen, by its button or its key', async () => {
    const world = walkWorld({ me: { actions } });
    const { svg } = await openMap();
    expect(screen.queryByRole('button', { name: 'Wait' })).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Settings: Rest' }));
    fireEvent.click(screen.getByRole('radio', { name: '15 s' }));
    fireEvent.click(screen.getByRole('button', { name: 'Rest' }));
    await waitFor(() => expect(world.otherActions).toHaveLength(1));
    arrives(world, 6, 25, 10);
    await waitFor(() => expect(screen.getByRole('button', { name: 'Rest' })).toBeEnabled());
    fireEvent.keyDown(svg, { key: 'r' });
    await waitFor(() => expect(world.otherActions).toHaveLength(2));
    expect(world.otherActions[1]).toEqual({ type: 'rest', params: { duration: 15 } });
  });

  it('to full goes on for as long as the server says that there is more', async () => {
    const world = walkWorld({
      me: { actions, hp: 2 },
      onRest: (index) => (index === 0 ? {} : { ended: 'whole' }),
    });
    const { svg } = await openMap();
    fireEvent.keyDown(svg, { key: 'f' });
    await waitFor(() => expect(world.rests()).toEqual([{ entity: ME, ifVersion: 5 }]));
    await aWhile();
    expect(world.rests()).toHaveLength(1);
    arrives(world, 6, 70, 6);
    await waitFor(() => expect(world.rests()).toHaveLength(2));
    expect(world.rests()[1]).toEqual({ entity: ME, ifVersion: 6 });
    // Not whole by the client's reckoning: only the server's answer counts.
    arrives(world, 7, 130, 8);
    await aWhile();
    expect(world.rests()).toHaveLength(2);
    expect(screen.getByRole('button', { name: 'Rest to full' })).toBeEnabled();
    expect(screen.queryByText(/^Stopped/)).toBeNull();
  });

  it.each([
    [{ ended: 'mob-in-sight', mob: GOBLIN }, 'Stopped: a goblin is in sight'],
    [{ ended: 'hurt' }, 'Stopped: you were hurt'],
    [{ ended: 'cut-short' }, 'Stopped: something disturbed your rest'],
  ] as const)('to full says why it is over: %o', async (outcome, words) => {
    const world = walkWorld({
      me: { actions, hp: 2 },
      others: [mobAt(24, 20)],
      onRest: () => outcome,
    });
    await openMap();
    fireEvent.click(screen.getByRole('button', { name: 'Rest to full' }));
    expect(await screen.findByText(words)).toBeInTheDocument();
    arrives(world, 6, 20, 3);
    await waitFor(() => expect(screen.getByRole('button', { name: 'Rest to full' })).toBeEnabled());
    expect(world.rests()).toHaveLength(1);
  });

  it('to full can be stopped, and is not offered to one that is whole', async () => {
    const world = walkWorld({ me: { actions, hp: 2 } });
    await openMap();
    fireEvent.click(screen.getByRole('button', { name: 'Rest to full' }));
    await waitFor(() => expect(world.rests()).toHaveLength(1));
    fireEvent.click(screen.getByRole('button', { name: 'Stop resting' }));
    arrives(world, 6, 70, 10);
    await aWhile();
    expect(world.rests()).toHaveLength(1);
    expect(screen.getByRole('button', { name: 'Rest to full' })).toBeDisabled();
  });
});
