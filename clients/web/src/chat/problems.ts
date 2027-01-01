// Why a message can't be sent, or why the server didn't do what was asked about one.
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

/** Whether `draft` may be sent, as a new message or an edited one. */
export function sendable(draft: string): boolean {
  return draft.trim() !== '' && textProblem(draft) === null;
}

const REFUSALS: Record<number, string> = {
  403: 'it is not your message.',
  404: 'the message is gone.',
  409: 'the message was deleted meanwhile.',
};

function refusal(err: ApiError): string {
  if (err.status === 429) {
    const wait = err.retryAfter === undefined ? 'a moment' : formatTime(err.retryAfter);
    return `too many messages. Try again in ${wait}.`;
  }
  if (err.status === 400) return err.detail ?? err.worldError ?? 'the server refused the text.';
  return REFUSALS[err.status] ?? err.userMessage();
}

/** What failed, as in "Not sent", and why. */
export function chatProblem(failed: string, err: unknown): string {
  return `${failed}: ${isApiError(err) ? refusal(err) : errorMessage(err)}`;
}
