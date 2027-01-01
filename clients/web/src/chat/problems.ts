// Why a message can't be sent, or wasn't.
import { errorMessage, isApiError, type ApiError } from '../api/client.ts';
import { formatNumber, formatTime } from '../format/units.ts';

/** In code points, after trimming (docs/chat.md). */
export const MAX_CHAT_LENGTH = 500;

/** Why `draft` can't be sent as it is; null when it can (or is empty). */
export function textProblem(draft: string): string | null {
  const length = Array.from(draft.trim()).length;
  if (length <= MAX_CHAT_LENGTH) return null;
  return `Too long: ${formatNumber(length)} of ${MAX_CHAT_LENGTH} characters.`;
}

function refusal(err: ApiError): string {
  if (err.status === 429) {
    const wait = err.retryAfter === undefined ? 'a moment' : formatTime(err.retryAfter);
    return `too many messages. Try again in ${wait}.`;
  }
  if (err.status === 400) return err.detail ?? err.worldError ?? 'the server refused the text.';
  return err.userMessage();
}

export function sendProblem(err: unknown): string {
  return `Not sent: ${isApiError(err) ? refusal(err) : errorMessage(err)}`;
}
