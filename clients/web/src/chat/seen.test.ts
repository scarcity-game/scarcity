import { describe, expect, it } from 'vitest';
import { markSeen, markSeenAtLoad, SEEN, SEEN_ROOMS, seenNewest } from './seen.ts';

function reader(userId: string, gameId: string) {
  return { userId, gameId };
}
const FIRST = reader('u1', 'game:first');

function game(index: number) {
  return reader('u1', `game:${index}`);
}

describe('what was seen', () => {
  it('is kept for each user and game apart', () => {
    markSeenAtLoad(FIRST, 7);
    markSeenAtLoad(reader('u1', 'game:other'), 3);
    markSeenAtLoad(reader('u2', 'game:first'), 5);
    markSeen(FIRST, 9);
    expect(seenNewest(FIRST)).toBe(9);
    expect(seenNewest(reader('u1', 'game:other'))).toBe(3);
    expect(seenNewest(reader('u2', 'game:first'))).toBe(5);
  });

  it('never goes back, and loading again does not see what arrived since', () => {
    markSeenAtLoad(FIRST, 7);
    markSeenAtLoad(FIRST, 12);
    markSeen(FIRST, 2);
    expect(seenNewest(FIRST)).toBe(7);
  });

  it('forgets the room looked at longest ago, in one stored value', () => {
    for (let index = 0; index < SEEN_ROOMS; index++) markSeenAtLoad(game(index), index);
    // Looked at again, so the next one is the oldest.
    markSeenAtLoad(game(0), 100);
    markSeenAtLoad(game(SEEN_ROOMS), 1);
    expect(window.localStorage.length).toBe(1);
    const stored = JSON.parse(window.localStorage.getItem(SEEN.storageKey)!) as unknown[];
    expect(stored).toHaveLength(SEEN_ROOMS);
    expect(seenNewest(game(0))).toBe(0);
    expect(seenNewest(game(1))).toBe(-1);
    expect(seenNewest(game(SEEN_ROOMS))).toBe(1);
  });
});
