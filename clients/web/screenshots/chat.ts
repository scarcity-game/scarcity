// A game's chat window, and the scenes that show it.
import type { Page } from '@playwright/test';
import { socketControl } from './mock.ts';
import { GAME, USER } from './fixtures.ts';

function at(minute: number): string {
  return new Date(Date.UTC(2026, 11, 31, 18, minute)).toISOString();
}

function line(id: number, speaker: string, text: string) {
  return { id, revision: 1, speaker, text, sentAt: at(2 + id) };
}

const ROOM = [
  line(1, 'brannoc', 'anyone else get swarmed by jackals on depth 2?'),
  line(
    2,
    'mirel',
    'a very long word has to wrap: aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa',
  ),
  line(3, USER.username, 'I just yelled at them. did not help'),
  { id: 4, revision: 2, speaker: 'brannoc', sentAt: at(6), deletedAt: at(8) },
  {
    ...line(5, 'mirel', 'yes. back into the corridor, they come one at a time'),
    revision: 2,
    editedAt: at(9),
  },
  line(6, 'brannoc', '<b>this is shown as typed</b>'),
  line(7, USER.username, 'next time I bring a door to stand in'),
];

const HISTORY = {
  revisions: [
    { revision: 1, text: 'yes. run', writtenAt: at(7) },
    {
      revision: 2,
      text: 'yes. back into the corridor, they come one at a time',
      writtenAt: at(9),
    },
  ],
};

/** Loads the page again with a room that has something in it. */
async function fillRoom(page: Page): Promise<void> {
  await page.route('**/api/chat/games/*/messages', (route) =>
    route.request().method() === 'POST'
      ? route.fulfill({ status: 429, headers: { 'Retry-After': '7' } })
      : route.fulfill({ json: { messages: ROOM } }),
  );
  await page.route('**/api/chat/games/*/messages/*/history', (route) =>
    route.fulfill({ json: HISTORY }),
  );
  await page.reload();
  await page.locator('[data-entity-id]').first().waitFor();
  await page.waitForLoadState('networkidle');
}

function chatButton(page: Page) {
  return page.getByRole('button', { name: /^Chat( \(\d+\))?$/ });
}

async function openChat(page: Page): Promise<void> {
  await fillRoom(page);
  await chatButton(page).click();
  await page.locator('.chat-line').first().waitFor();
}

function ownLine(page: Page) {
  return page.locator('.chat-line[data-own]').last();
}

export async function chatConversation(page: Page): Promise<void> {
  await openChat(page);
  await page.getByRole('button', { name: 'edited' }).click();
  await page.getByRole('list', { name: 'History of this message' }).waitFor();
  // Pointed at, so that the controls of one's own line show.
  await ownLine(page).hover();
}

/** A game in whose room nothing was said. */
export async function chatEmpty(page: Page): Promise<void> {
  await chatButton(page).click();
  await page.getByText('Nobody has said anything').waitFor();
}

/** Dragged off its column by its title. */
export async function chatFloating(page: Page): Promise<void> {
  await openChat(page);
  await page.getByRole('button', { name: 'Expand Chat', exact: true }).click();
}

export async function chatEditing(page: Page): Promise<void> {
  await openChat(page);
  await ownLine(page).getByRole('button', { name: 'Edit' }).click();
  await page.getByRole('textbox', { name: 'Edit message' }).fill('next time I bring a door');
}

export async function chatEditDeleted(page: Page): Promise<void> {
  await chatEditing(page);
  const message = { id: 7, revision: 2, speaker: USER.username, sentAt: at(9), deletedAt: at(10) };
  for (const socket of socketControl.sockets)
    socket.send(JSON.stringify({ type: 'chat', game: GAME, message }));
  await page.getByText('This message was deleted').waitFor();
}

export async function chatKeysHeld(page: Page): Promise<void> {
  await openChat(page);
  // A click that doesn't take the focus first, so the field goes with the focus in it.
  await chatButton(page).dispatchEvent('click');
  await page.getByText('Keys are off').waitFor();
}

export async function chatDeleting(page: Page): Promise<void> {
  await openChat(page);
  await ownLine(page).getByRole('button', { name: 'Delete' }).click();
}

export async function chatRefused(page: Page): Promise<void> {
  await openChat(page);
  const field = page.getByRole('textbox', { name: 'Chat message' });
  await field.fill('one more thing, then I will stop typing, promise');
  await field.press('Enter');
  await page.getByText('Not sent:').waitFor();
}

export async function chatUnread(page: Page): Promise<void> {
  // Looked at once, and closed.
  await openChat(page);
  await page.getByRole('button', { name: 'Close Chat', exact: true }).click();
  const news = [line(8, 'mirel', 'are you there?'), line(9, 'brannoc', 'hello?')];
  for (const socket of socketControl.sockets)
    for (const message of news) socket.send(JSON.stringify({ type: 'chat', game: GAME, message }));
  await page.getByRole('button', { name: 'Chat (2)' }).waitFor();
  // Off the map, so that nothing there is pointed at.
  await page.mouse.move(0, 0);
}

/** Someone with no character in the area: the test room's user has none. */
export async function chatSpectator(page: Page): Promise<void> {
  await openChat(page);
}
