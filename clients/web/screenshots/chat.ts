// The chat room of the OOC tab, and the scenes that show it.
import type { Page } from '@playwright/test';
import { socketControl } from './mock.ts';
import { USER } from './fixtures.ts';

function line(id: number, username: string, text: string) {
  const sentAt = new Date(Date.UTC(2026, 11, 31, 18, 2 + id)).toISOString();
  return { id, username, text, sentAt };
}

const ROOM = [
  line(1, 'brannoc', 'anyone else get swarmed by jackals on depth 2?'),
  line(2, 'mirel', 'yes. back into the corridor, they come one at a time'),
  line(3, USER.username, 'I just yelled at them. did not help'),
  line(4, 'brannoc', 'of course it did not'),
  line(
    5,
    'mirel',
    'a very long word has to wrap: aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa',
  ),
  line(6, 'brannoc', '<b>this is shown as typed</b>'),
];

/** Loads the page again with a room that has something in it. */
async function fillRoom(page: Page, mayDelete = false): Promise<void> {
  await page.route('**/api/chat/messages', (route) =>
    route.request().method() === 'POST'
      ? route.fulfill({ status: 429, headers: { 'Retry-After': '7' } })
      : route.fulfill({ json: { messages: ROOM, mayDelete } }),
  );
  await page.reload();
  await page.locator('[data-entity-id]').first().waitFor();
  await page.waitForLoadState('networkidle');
}

async function openOoc(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Expand Log', exact: true }).click();
  await page.getByRole('tab', { name: /^OOC/ }).click();
  await page.locator('.chat-line').first().waitFor();
}

export async function chatConversation(page: Page): Promise<void> {
  await fillRoom(page);
  await openOoc(page);
}

export async function chatRefused(page: Page): Promise<void> {
  await chatConversation(page);
  const field = page.getByRole('textbox', { name: 'Chat message' });
  await field.fill('one more thing, then I will stop typing, promise');
  await field.press('Enter');
  await page.getByText('Not sent:').waitFor();
}

export async function chatUnread(page: Page): Promise<void> {
  // Looked at once, and the log put back.
  await chatConversation(page);
  await page.getByRole('button', { name: 'Put Log back', exact: true }).click();
  const news = [line(7, 'mirel', 'are you there?'), line(8, 'brannoc', 'hello?')];
  for (const socket of socketControl.sockets)
    for (const message of news) socket.send(JSON.stringify({ type: 'chat', message }));
  await page.getByRole('button', { name: '2 new in OOC' }).waitFor();
  // Off the map, so that nothing there is pointed at.
  await page.mouse.move(0, 0);
}

export async function chatUnreadTab(page: Page): Promise<void> {
  await chatUnread(page);
  await page.getByRole('button', { name: 'Expand Log', exact: true }).click();
}

export async function chatAdmin(page: Page): Promise<void> {
  await fillRoom(page, true);
  await openOoc(page);
  await page.getByRole('button', { name: 'Delete message from brannoc' }).last().click();
}
