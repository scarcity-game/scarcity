import { MESSAGE_CATEGORIES, minLevelPreference } from '../prefs/messages.ts';
import { writePreference } from '../prefs/store.ts';

/** Sets every category's minimum level to 0, so a test sees every entry it logs (the default hides most). */
export function showEveryMessage(): void {
  for (const { id } of MESSAGE_CATEGORIES) writePreference(minLevelPreference(id), 0);
}
